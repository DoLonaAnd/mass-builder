package com.claudechat.massbuild;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.UUID;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.World;

/** Server-side selections, placement jobs (spread over ticks) and undo history. */
public final class Builder {
    public static final int FILL = 0, WALLS = 1, FLOOR = 2, LINE = 3, EXTEND = 4;
    public static final String[] MODES = { "範囲", "壁", "床", "線・柱", "面延長" };
    public static final String[] MODE_IDS = { "fill", "walls", "floor", "line", "extend" };

    // ------------------------------------------------------------------ session
    public static final class Session {
        public BlockPos p1, p2;
        public String block;
        public int meta, mode;
        final ArrayDeque<Record> history = new ArrayDeque<Record>();
    }

    private static final Map<UUID, Session> SESSIONS = new HashMap<UUID, Session>();
    private static final List<Job> JOBS = new ArrayList<Job>();

    public static Session session(EntityPlayer p) {
        Session s = SESSIONS.get(p.func_110124_au());
        if (s == null) {
            s = new Session();
            SESSIONS.put(p.func_110124_au(), s);
            ItemStack w = MassBuild.heldWand(p);
            if (w != null && w.func_77942_o()) load(s, w.func_77978_p()); // restore after a restart
        }
        return s;
    }

    static void load(Session s, NBTTagCompound t) {
        if (t.func_74764_b("p1")) s.p1 = pos(t.func_74759_k("p1"));
        if (t.func_74764_b("p2")) s.p2 = pos(t.func_74759_k("p2"));
        if (t.func_74764_b("block")) { s.block = t.func_74779_i("block"); s.meta = t.func_74762_e("meta"); }
        s.mode = Math.max(0, Math.min(EXTEND, t.func_74762_e("mode")));
    }

    private static BlockPos pos(int[] a) { return a != null && a.length == 3 ? new BlockPos(a[0], a[1], a[2]) : null; }
    private static int[] arr(BlockPos p) { return new int[] { p.func_177958_n(), p.func_177956_o(), p.func_177952_p() }; }

    /** Mirror the session into the held wand so the client can show it. */
    public static void sync(EntityPlayer p) {
        ItemStack w = MassBuild.heldWand(p);
        if (w == null) return;
        Session s = session(p);
        NBTTagCompound t = w.func_77942_o() ? w.func_77978_p() : new NBTTagCompound();
        if (s.p1 != null) t.func_74783_a("p1", arr(s.p1)); else t.func_82580_o("p1");
        if (s.p2 != null) t.func_74783_a("p2", arr(s.p2)); else t.func_82580_o("p2");
        if (s.block != null) { t.func_74778_a("block", s.block); t.func_74768_a("meta", s.meta); }
        t.func_74768_a("mode", s.mode);
        w.func_77982_d(t);
    }

    public static void msg(EntityPlayer p, String text) { p.func_145747_a(new TextComponentString(text)); }

    // ------------------------------------------------------------------ blocks
    public static IBlockState state(Session s) {
        if (s.block == null) return null;
        Block b = Block.func_149684_b(s.block);
        if (b == null) return null;
        try { return b.func_176203_a(s.meta); } catch (Throwable t) { return b.func_176223_P(); }
    }

    public static String blockName(String id, int meta) {
        if (id == null) return "未選択";
        try {
            Block b = Block.func_149684_b(id);
            net.minecraft.item.Item it = net.minecraft.item.Item.func_150898_a(b);
            if (it != null) return new ItemStack(it, 1, meta).func_82833_r();
            return b.func_149732_F();
        } catch (Throwable t) { return id; }
    }

    private static final Set<String> RESTRICTED = new HashSet<String>(Arrays.asList(
            "minecraft:command_block", "minecraft:chain_command_block", "minecraft:repeating_command_block", "minecraft:structure_block"));

    public static boolean allowed(EntityPlayer p, IBlockState st) {
        ResourceLocation r = st.func_177230_c().getRegistryName();
        return r == null || !RESTRICTED.contains(r.toString()) || p.func_70003_b(2, "massbuild");
    }

    public static void pick(EntityPlayer p, IBlockState st) {
        Block b = st.func_177230_c();
        if (b.getRegistryName() == null) return;
        if (!allowed(p, st)) { msg(p, "§cこのブロックは選べません"); return; }
        Session s = session(p);
        s.block = b.getRegistryName().toString();
        s.meta = b.func_176201_c(st);
        sync(p);
        msg(p, "§a置くブロック: §f" + blockName(s.block, s.meta));
    }

    // ------------------------------------------------------------------ shapes
    static int min(int a, int b) { return Math.min(a, b); }

    /** Number of blocks the shape covers. */
    public static long count(int mode, BlockPos a, BlockPos b) {
        long dx = Math.abs(a.func_177958_n() - b.func_177958_n()) + 1, dz = Math.abs(a.func_177952_p() - b.func_177952_p()) + 1;
        long dy = Math.abs(clampY(a.func_177956_o()) - clampY(b.func_177956_o())) + 1;
        switch (mode) {
            case FILL: return dx * dy * dz;
            case WALLS: return (dx == 1 || dz == 1 ? dx * dz : 2 * (dx + dz) - 4) * dy;
            case FLOOR: return dx * dz;
            case LINE: return Math.max(dx, Math.max(dy, dz));
            default: return 0;
        }
    }

    static int clampY(int y) { return Math.max(0, Math.min(255, y)); }

    static Iterator<BlockPos> shape(final int mode, BlockPos a, BlockPos b) {
        final int x0 = min(a.func_177958_n(), b.func_177958_n()), x1 = Math.max(a.func_177958_n(), b.func_177958_n());
        final int z0 = min(a.func_177952_p(), b.func_177952_p()), z1 = Math.max(a.func_177952_p(), b.func_177952_p());
        int ya = clampY(a.func_177956_o()), yb = clampY(b.func_177956_o());
        final int y0 = mode == FLOOR ? ya : min(ya, yb), y1 = mode == FLOOR ? ya : Math.max(ya, yb);
        if (mode == LINE) {
            final int ax = a.func_177958_n(), ay = ya, az = a.func_177952_p();
            final int dx = b.func_177958_n() - ax, dy = yb - ay, dz = b.func_177952_p() - az;
            final int n = Math.max(Math.abs(dx), Math.max(Math.abs(dy), Math.abs(dz)));
            return new Iterator<BlockPos>() {
                int i = 0;
                public boolean hasNext() { return i <= n; }
                public BlockPos next() {
                    if (i > n) throw new NoSuchElementException();
                    double f = n == 0 ? 0 : (double) i / n;
                    i++;
                    return new BlockPos(ax + (int) Math.round(dx * f), ay + (int) Math.round(dy * f), az + (int) Math.round(dz * f));
                }
            };
        }
        return new Iterator<BlockPos>() {
            int x = x0, y = y0, z = z0;
            boolean done = false;
            BlockPos nextPos = advance(true);

            private BlockPos advance(boolean first) {
                while (true) {
                    if (!first) {
                        if (++x > x1) { x = x0; if (++z > z1) { z = z0; if (++y > y1) return null; } }
                    }
                    first = false;
                    if (mode != WALLS || x == x0 || x == x1 || z == z0 || z == z1) return new BlockPos(x, y, z);
                }
            }
            public boolean hasNext() { return nextPos != null; }
            public BlockPos next() {
                if (nextPos == null) throw new NoSuchElementException();
                BlockPos r = nextPos;
                nextPos = advance(false);
                return r;
            }
        };
    }

    /** Same-state blocks connected on the clicked face's plane, each extended one block outwards. */
    static List<BlockPos> extendTargets(World w, BlockPos start, EnumFacing face, int cap) {
        IBlockState src = w.func_180495_p(start);
        List<BlockPos> out = new ArrayList<BlockPos>();
        Set<BlockPos> seen = new HashSet<BlockPos>();
        ArrayDeque<BlockPos> q = new ArrayDeque<BlockPos>();
        q.add(start); seen.add(start);
        List<EnumFacing> dirs = new ArrayList<EnumFacing>();
        for (EnumFacing f : EnumFacing.values()) if (f != face && f != face.func_176734_d()) dirs.add(f);
        while (!q.isEmpty() && (cap <= 0 || out.size() < cap)) {
            BlockPos p = q.poll();
            BlockPos t = p.func_177972_a(face);
            if (t.func_177956_o() < 0 || t.func_177956_o() > 255) continue;
            if (!replaceable(w, t)) continue;
            out.add(t);
            for (EnumFacing d : dirs) {
                BlockPos n = p.func_177972_a(d);
                if (seen.add(n) && w.func_180495_p(n) == src) q.add(n);
            }
        }
        return out;
    }

    static boolean replaceable(World w, BlockPos p) {
        try { return w.func_180495_p(p).func_177230_c().func_176200_f(w, p); } catch (Throwable t) { return false; }
    }

    // ------------------------------------------------------------------ jobs
    static final class Record {
        final int dim;
        final IBlockState placed;
        long[] pos = new long[256];
        IBlockState[] prev = new IBlockState[256];
        int n;
        Record(int dim, IBlockState placed) { this.dim = dim; this.placed = placed; }
        void add(BlockPos p, IBlockState s) {
            if (n == pos.length) { pos = Arrays.copyOf(pos, n * 2); prev = Arrays.copyOf(prev, n * 2); }
            pos[n] = p.func_177986_g(); prev[n] = s; n++;
        }
    }

    static final class Job {
        final World w;
        final EntityPlayer owner;
        final IBlockState state;
        final Iterator<BlockPos> it;
        final Record rec, undo;
        int done, undoIdx;
        Job(World w, EntityPlayer owner, IBlockState state, Iterator<BlockPos> it, Record rec, Record undo) {
            this.w = w; this.owner = owner; this.state = state; this.it = it; this.rec = rec; this.undo = undo;
            this.undoIdx = undo == null ? 0 : undo.n - 1;
        }
    }

    static boolean busy(EntityPlayer p) {
        for (Job j : JOBS) if (j.owner == p) return true;
        return false;
    }

    /** Start a shape between the session points. */
    public static void run(EntityPlayer p, int mode) {
        Session s = session(p);
        if (mode == EXTEND) { msg(p, "§e面延長モードでは、ブロックの面を右クリックしてください"); return; }
        if (s.p1 == null || s.p2 == null) { msg(p, "§e始点（左クリック）と終点（右クリック）を指定してください"); return; }
        IBlockState st = state(s);
        if (st == null) { msg(p, "§e置くブロックを選んでください（スニーク＋右クリックでブロックを選択）"); return; }
        long n = count(mode, s.p1, s.p2);
        if (!checkLimit(p, n)) return;
        start(p, st, shape(mode, s.p1, s.p2), n);
    }

    public static void extend(EntityPlayer p, World w, BlockPos pos, EnumFacing face) {
        Session s = session(p);
        IBlockState st = state(s);
        if (st == null) st = w.func_180495_p(pos); // like a building wand: same block as clicked
        if (!allowed(p, st)) { msg(p, "§cこのブロックは置けません"); return; }
        int cap = Config.extendMax;
        if (Config.maxBlocks > 0) cap = cap <= 0 ? Config.maxBlocks : Math.min(cap, Config.maxBlocks);
        List<BlockPos> t = extendTargets(w, pos, face, cap);
        if (t.isEmpty()) { msg(p, "§7置ける場所がありません"); return; }
        start(p, st, t.iterator(), t.size());
    }

    static boolean checkLimit(EntityPlayer p, long n) {
        if (Config.maxBlocks > 0 && n > Config.maxBlocks) {
            msg(p, "§c" + String.format("%,d", n) + " 個は上限（" + String.format("%,d", Config.maxBlocks) + " 個）を超えています");
            return false;
        }
        return true;
    }

    static void start(EntityPlayer p, IBlockState st, Iterator<BlockPos> it, long n) {
        if (busy(p)) { msg(p, "§e前の設置がまだ終わっていません"); return; }
        if (!allowed(p, st)) { msg(p, "§cこのブロックは置けません"); return; }
        Record rec = new Record(p.field_71093_bK, st);
        JOBS.add(new Job(p.field_70170_p, p, st, it, rec, null));
        if (n > Config.perTick) msg(p, "§7" + String.format("%,d", n) + " 個を設置しています…");
    }

    public static void undo(EntityPlayer p) {
        Session s = session(p);
        if (busy(p)) { msg(p, "§e設置中は元に戻せません"); return; }
        Record r = s.history.pollLast();
        if (r == null) { msg(p, "§7元に戻せる操作がありません"); return; }
        if (r.dim != p.field_71093_bK) { s.history.addLast(r); msg(p, "§e別のディメンションの操作です。そのディメンションで実行してください"); return; }
        JOBS.add(new Job(p.field_70170_p, p, null, null, null, r));
        if (r.n > Config.perTick) msg(p, "§7元に戻しています…");
    }

    /** Called every server tick. */
    public static void tick() {
        if (JOBS.isEmpty()) return;
        int budget = Math.max(1, Config.perTick);
        for (Iterator<Job> ji = JOBS.iterator(); ji.hasNext() && budget > 0; ) {
            Job j = ji.next();
            boolean finished;
            if (j.undo == null) {
                while (budget > 0 && j.it.hasNext()) {
                    BlockPos pos = j.it.next();
                    budget--;
                    if (pos.func_177956_o() < 0 || pos.func_177956_o() > 255) continue;
                    IBlockState prev = j.w.func_180495_p(pos);
                    if (prev == j.state || !replaceable(j.w, pos)) continue;
                    if (j.w.func_180501_a(pos, j.state, 2)) { j.rec.add(pos, prev); j.done++; }
                }
                finished = !j.it.hasNext();
                if (finished) {
                    if (j.rec.n > 0) {
                        ArrayDeque<Record> h = session(j.owner).history;
                        h.addLast(j.rec);
                        while (h.size() > Math.max(1, Config.history)) h.pollFirst();
                    }
                    msg(j.owner, "§a設置しました: " + String.format("%,d", j.done) + " 個 §7（" + blockName(regName(j.state), j.state.func_177230_c().func_176201_c(j.state)) + "）");
                }
            } else {
                while (budget > 0 && j.undoIdx >= 0) {
                    BlockPos pos = BlockPos.func_177969_a(j.undo.pos[j.undoIdx]);
                    budget--;
                    if (j.w.func_180495_p(pos) == j.undo.placed && j.w.func_180501_a(pos, j.undo.prev[j.undoIdx], 2)) j.done++;
                    j.undoIdx--;
                }
                finished = j.undoIdx < 0;
                if (finished) msg(j.owner, "§a元に戻しました: " + String.format("%,d", j.done) + " 個");
            }
            if (finished) ji.remove();
        }
    }

    static String regName(IBlockState s) {
        ResourceLocation r = s.func_177230_c().getRegistryName();
        return r == null ? null : r.toString();
    }

    public static void clear() { JOBS.clear(); SESSIONS.clear(); }
}
