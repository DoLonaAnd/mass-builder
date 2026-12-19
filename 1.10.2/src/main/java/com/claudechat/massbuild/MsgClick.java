package com.claudechat.massbuild;

import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

/** Left-click with the wand (sent by the client so the block is never hit or broken). */
public class MsgClick implements IMessage {
    int x, y, z;
    boolean sneak;
    public MsgClick() {}
    public MsgClick(BlockPos p, boolean sneak) { x = p.func_177958_n(); y = p.func_177956_o(); z = p.func_177952_p(); this.sneak = sneak; }
    @Override public void toBytes(ByteBuf b) { b.writeInt(x); b.writeInt(y); b.writeInt(z); b.writeBoolean(sneak); }
    @Override public void fromBytes(ByteBuf b) { x = b.readInt(); y = b.readInt(); z = b.readInt(); sneak = b.readBoolean(); }

    public static class Handler implements IMessageHandler<MsgClick, IMessage> {
        @Override public IMessage onMessage(final MsgClick m, MessageContext ctx) {
            final EntityPlayerMP p = ctx.getServerHandler().field_147369_b;
            net.minecraftforge.fml.common.FMLCommonHandler.instance().getMinecraftServerInstance().func_152344_a(new Runnable() { public void run() {
                if (MassBuild.heldWand(p) == null) return;
                if (m.sneak) { Builder.undo(p); return; }
                Builder.Session s = Builder.session(p);
                s.p1 = new BlockPos(m.x, m.y, m.z);
                Builder.sync(p);
                Builder.msg(p, "§b始点: §f" + MassBuild.str(s.p1) + (s.p2 != null ? "  §7" + MassBuild.size(s) : ""));
            }});
            return null;
        }
    }
}
