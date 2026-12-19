package com.claudechat.massbuild;

import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.SidedProxy;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.event.FMLServerStartingEvent;
import net.minecraftforge.fml.common.event.FMLServerStoppedEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import net.minecraftforge.fml.common.registry.GameRegistry;
import net.minecraftforge.fml.relauncher.Side;

/** Builder's wand + /mb: place many blocks at once without using items. */
@Mod(modid = MassBuild.MODID, name = "Mass Builder", version = MassBuild.VERSION, acceptedMinecraftVersions = "[1.10.2]")
public class MassBuild {
    public static final String MODID = "massbuild";
    public static final String VERSION = "1.0.0";
    public static ItemWand wand;
    public static SimpleNetworkWrapper net;

    @SidedProxy(clientSide = "com.claudechat.massbuild.client.ClientProxy", serverSide = "com.claudechat.massbuild.CommonProxy")
    public static CommonProxy proxy;

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent e) {
        Config.load(e.getSuggestedConfigurationFile());
        wand = new ItemWand();
        wand.setRegistryName("builders_wand");
        wand.func_77655_b(MODID + ".builders_wand");
        wand.func_77637_a(CreativeTabs.field_78040_i);
        GameRegistry.register(wand);
        net = NetworkRegistry.INSTANCE.newSimpleChannel(MODID);
        net.registerMessage(MsgClick.Handler.class, MsgClick.class, 0, Side.SERVER);
        MinecraftForge.EVENT_BUS.register(this);
        proxy.preInit();
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent e) {
        GameRegistry.addRecipe(new ItemStack(wand, 1, 0), "  G", " S ", "S  ", 'G', Items.field_151043_k, 'S', Items.field_151055_y);
    }

    @Mod.EventHandler
    public void serverStarting(FMLServerStartingEvent e) { e.registerServerCommand(new Cmd()); }

    @Mod.EventHandler
    public void serverStopped(FMLServerStoppedEvent e) { Builder.clear(); }

    public static ItemStack heldWand(EntityPlayer p) {
        ItemStack s = p == null ? null : p.func_184614_ca();
        return s != null && s.func_77973_b() == wand ? s : null;
    }

    public static String str(BlockPos p) { return p.func_177958_n() + ", " + p.func_177956_o() + ", " + p.func_177952_p(); }

    public static String size(Builder.Session s) {
        int dx = Math.abs(s.p1.func_177958_n() - s.p2.func_177958_n()) + 1, dy = Math.abs(s.p1.func_177956_o() - s.p2.func_177956_o()) + 1, dz = Math.abs(s.p1.func_177952_p() - s.p2.func_177952_p()) + 1;
        return dx + "×" + dy + "×" + dz + "（" + Builder.MODES[s.mode] + " " + String.format("%,d", Builder.count(s.mode == Builder.EXTEND ? Builder.FILL : s.mode, s.p1, s.p2)) + " 個）";
    }

    /** Server: never break or hit blocks with the wand (the client sends its own click message). */
    @SubscribeEvent
    public void onLeftClick(PlayerInteractEvent.LeftClickBlock e) {
        if (heldWand(e.getEntityPlayer()) == null) return;
        e.setCanceled(true);
        if (e.getWorld().field_72995_K) proxy.leftClick(e.getPos());
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent e) {
        if (e.phase == TickEvent.Phase.END) Builder.tick();
    }
}
