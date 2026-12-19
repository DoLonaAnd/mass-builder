package com.claudechat.massbuild.client;

import com.claudechat.massbuild.Builder;
import com.claudechat.massbuild.CommonProxy;
import com.claudechat.massbuild.MassBuild;
import com.claudechat.massbuild.MsgClick;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

public class ClientProxy extends CommonProxy {
    private long lastClick;

    @Override
    public void preInit() {
        ModelLoader.setCustomModelResourceLocation(MassBuild.wand, 0, new ModelResourceLocation(MassBuild.MODID + ":builders_wand#inventory"));
        MinecraftForge.EVENT_BUS.register(this);
    }

    @Override
    public void leftClick(BlockPos pos) {
        long now = System.currentTimeMillis();
        if (now - lastClick < 250) return; // one message per click, not per tick
        lastClick = now;
        EntityPlayer p = Minecraft.func_71410_x().field_71439_g;
        MassBuild.net.sendToServer(new MsgClick(pos, p != null && p.func_70093_af()));
    }

    private static NBTTagCompound tag() {
        EntityPlayer p = Minecraft.func_71410_x().field_71439_g;
        ItemStack w = MassBuild.heldWand(p);
        return w == null ? null : (w.func_77942_o() ? w.func_77978_p() : new NBTTagCompound());
    }

    private static BlockPos pos(NBTTagCompound t, String k) {
        if (!t.func_74764_b(k)) return null;
        int[] a = t.func_74759_k(k);
        return a.length == 3 ? new BlockPos(a[0], a[1], a[2]) : null;
    }

    @SubscribeEvent
    public void onHud(RenderGameOverlayEvent.Post e) {
        if (e.getType() != RenderGameOverlayEvent.ElementType.TEXT) return;
        NBTTagCompound t = tag();
        if (t == null) return;
        Minecraft mc = Minecraft.func_71410_x();
        int mode = Math.max(0, Math.min(Builder.EXTEND, t.func_74762_e("mode")));
        String block = t.func_74764_b("block") ? Builder.blockName(t.func_74779_i("block"), t.func_74762_e("meta")) : (mode == Builder.EXTEND ? "クリックしたブロック" : "未選択");
        String l1 = "§e【" + Builder.MODES[mode] + "】 §f" + block;
        String l2;
        BlockPos a = pos(t, "p1"), b = pos(t, "p2");
        if (mode == Builder.EXTEND) l2 = "§7ブロックの面を右クリックで1層延ばす";
        else if (a == null || b == null) l2 = "§7" + (a == null ? "左クリックで始点" : "右クリックで終点") + "を指定";
        else {
            int dx = Math.abs(a.func_177958_n() - b.func_177958_n()) + 1, dy = Math.abs(a.func_177956_o() - b.func_177956_o()) + 1, dz = Math.abs(a.func_177952_p() - b.func_177952_p()) + 1;
            l2 = "§7" + dx + "×" + dy + "×" + dz + " = §f" + String.format("%,d", Builder.count(mode, a, b)) + " 個 §7（空中を右クリックで設置）";
        }
        int cx = e.getResolution().func_78326_a() / 2, cy = e.getResolution().func_78328_b() / 2;
        mc.field_71466_p.func_175063_a(l1, cx - mc.field_71466_p.func_78256_a(l1) / 2f, cy + 12, 0xFFFFFF);
        mc.field_71466_p.func_175063_a(l2, cx - mc.field_71466_p.func_78256_a(l2) / 2f, cy + 23, 0xFFFFFF);
    }

    @SubscribeEvent
    public void onRender(RenderWorldLastEvent e) {
        NBTTagCompound t = tag();
        if (t == null) return;
        BlockPos a = pos(t, "p1"), b = pos(t, "p2");
        if (a == null && b == null) return;
        EntityPlayer p = Minecraft.func_71410_x().field_71439_g;
        float pt = e.getPartialTicks();
        double cx = p.field_70142_S + (p.field_70165_t - p.field_70142_S) * pt;
        double cy = p.field_70137_T + (p.field_70163_u - p.field_70137_T) * pt;
        double cz = p.field_70136_U + (p.field_70161_v - p.field_70136_U) * pt;
        GlStateManager.func_179094_E();
        GlStateManager.func_179090_x();
        GlStateManager.func_179097_i();
        GlStateManager.func_187441_d(2.0F);
        if (a != null) box(a, a, cx, cy, cz, 0.2F, 0.6F, 1.0F);
        if (b != null) box(b, b, cx, cy, cz, 1.0F, 0.6F, 0.2F);
        if (a != null && b != null) box(a, b, cx, cy, cz, 1.0F, 1.0F, 1.0F);
        GlStateManager.func_179126_j();
        GlStateManager.func_179098_w();
        GlStateManager.func_179121_F();
    }

    private static void box(BlockPos a, BlockPos b, double cx, double cy, double cz, float r, float g, float bl) {
        double e = 0.002;
        AxisAlignedBB bb = new AxisAlignedBB(Math.min(a.func_177958_n(), b.func_177958_n()) - e, Math.min(a.func_177956_o(), b.func_177956_o()) - e, Math.min(a.func_177952_p(), b.func_177952_p()) - e,
                Math.max(a.func_177958_n(), b.func_177958_n()) + 1 + e, Math.max(a.func_177956_o(), b.func_177956_o()) + 1 + e, Math.max(a.func_177952_p(), b.func_177952_p()) + 1 + e);
        RenderGlobal.func_189697_a(bb.func_72317_d(-cx, -cy, -cz), r, g, bl, 0.9F);
    }
}
