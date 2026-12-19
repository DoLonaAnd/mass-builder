package com.claudechat.massbuild;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.block.Block;
import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;

/** /mb pos1|pos2 [x y z], /mb block <id> [meta], /mb fill|walls|floor|line [id [meta]], /mb undo, /mb limit [n] */
public class Cmd extends CommandBase {
    @Override public String func_71517_b() { return "mb"; }
    @Override public String func_71518_a(ICommandSender s) { return "/mb pos1|pos2 [x y z] ／ /mb block <ID> [メタ] ／ /mb fill|walls|floor|line [ID] [メタ] ／ /mb undo ／ /mb limit [数]"; }
    @Override public int func_82362_a() { return 0; }
    @Override public boolean func_184882_a(MinecraftServer m, ICommandSender s) { return true; }

    @Override
    public void func_184881_a(MinecraftServer srv, ICommandSender sender, String[] a) throws CommandException {
        if (!(sender instanceof EntityPlayer)) throw new CommandException("プレイヤーだけが使えます");
        EntityPlayer p = (EntityPlayer) sender;
        if (a.length == 0) { Builder.msg(p, "§e" + func_71518_a(sender)); return; }
        Builder.Session s = Builder.session(p);
        String sub = a[0].toLowerCase();
        if (sub.equals("pos1") || sub.equals("pos2")) {
            BlockPos pos = a.length >= 4 ? func_175757_a(sender, a, 1, false)
                    : new BlockPos((int) Math.floor(p.field_70165_t), (int) Math.floor(p.field_70163_u), (int) Math.floor(p.field_70161_v));
            if (sub.equals("pos1")) s.p1 = pos; else s.p2 = pos;
            Builder.sync(p);
            Builder.msg(p, "§b" + (sub.equals("pos1") ? "始点" : "終点") + ": §f" + MassBuild.str(pos) + (s.p1 != null && s.p2 != null ? "  §7" + MassBuild.size(s) : ""));
            return;
        }
        if (sub.equals("block")) {
            if (a.length < 2) throw new CommandException("/mb block <ブロックID> [メタ]");
            setBlock(p, s, a[1], a.length >= 3 ? a[2] : null);
            return;
        }
        if (sub.equals("undo")) { Builder.undo(p); return; }
        if (sub.equals("limit")) {
            if (a.length == 1) { Builder.msg(p, "§e1回の上限: §f" + (Config.maxBlocks == 0 ? "なし" : String.format("%,d 個", Config.maxBlocks))); return; }
            if (!p.func_70003_b(2, "mb")) throw new CommandException("上限の変更はOPだけができます");
            int v;
            try { v = Integer.parseInt(a[1]); } catch (NumberFormatException e) { throw new CommandException("数値を指定してください（0 = 上限なし）"); }
            Config.setMax(v);
            Builder.msg(p, "§a1回の上限を " + (Config.maxBlocks == 0 ? "なし" : String.format("%,d 個", Config.maxBlocks)) + " にしました");
            return;
        }
        int mode = Arrays.asList(Builder.MODE_IDS).indexOf(sub);
        if (mode < 0 || mode == Builder.EXTEND) throw new CommandException(func_71518_a(sender));
        if (a.length >= 2) setBlock(p, s, a[1], a.length >= 3 ? a[2] : null);
        Builder.run(p, mode);
    }

    private static void setBlock(EntityPlayer p, Builder.Session s, String id, String meta) throws CommandException {
        Block b = Block.func_149684_b(id.contains(":") ? id : "minecraft:" + id);
        if (b == null || b.getRegistryName() == null) throw new CommandException("ブロック「" + id + "」が見つかりません");
        int m = 0;
        if (meta != null) { try { m = Integer.parseInt(meta); } catch (NumberFormatException e) { throw new CommandException("メタは数値で指定してください"); } }
        net.minecraft.block.state.IBlockState st;
        try { st = b.func_176203_a(m); } catch (Throwable t) { st = b.func_176223_P(); }
        Builder.pick(p, st);
    }

    @Override
    public List<String> func_184883_a(MinecraftServer srv, ICommandSender s, String[] a, BlockPos pos) {
        if (a.length == 1) return func_175762_a(a, Arrays.asList("pos1", "pos2", "block", "fill", "walls", "floor", "line", "undo", "limit"));
        if (a.length == 2 && Arrays.asList("block", "fill", "walls", "floor", "line").contains(a[0].toLowerCase())) {
            List<String> ids = new ArrayList<String>();
            for (ResourceLocation r : Block.field_149771_c.func_148742_b()) ids.add(r.toString());
            return func_175762_a(a, ids);
        }
        return java.util.Collections.emptyList();
    }
}
