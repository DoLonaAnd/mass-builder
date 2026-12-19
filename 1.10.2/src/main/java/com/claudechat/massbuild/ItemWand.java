package com.claudechat.massbuild;

import java.util.List;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

public class ItemWand extends Item {
    public ItemWand() { func_77625_d(1); }

    /** Right-click on a block: pick (sneak), extend (extend mode) or set the end point. */
    @Override
    public EnumActionResult func_180614_a(ItemStack stack, EntityPlayer p, World w, BlockPos pos, EnumHand hand, EnumFacing face, float hx, float hy, float hz) {
        if (w.field_72995_K) return EnumActionResult.SUCCESS;
        Builder.Session s = Builder.session(p);
        if (p.func_70093_af()) Builder.pick(p, w.func_180495_p(pos));
        else if (s.mode == Builder.EXTEND) Builder.extend(p, w, pos, face);
        else {
            s.p2 = pos;
            Builder.sync(p);
            Builder.msg(p, "§b終点: §f" + MassBuild.str(pos) + (s.p1 != null ? "  §7" + MassBuild.size(s) : "") + "  §8（空中を右クリックで設置）");
        }
        return EnumActionResult.SUCCESS;
    }

    /** Right-click in the air: build (or change mode when sneaking). */
    @Override
    public ActionResult<ItemStack> func_77659_a(ItemStack stack, World w, EntityPlayer p, EnumHand hand) {
        if (!w.field_72995_K) {
            Builder.Session s = Builder.session(p);
            if (p.func_70093_af()) {
                s.mode = (s.mode + 1) % Builder.MODES.length;
                Builder.sync(p);
                Builder.msg(p, "§eモード: §f" + Builder.MODES[s.mode] + (s.p1 != null && s.p2 != null && s.mode != Builder.EXTEND ? "  §7" + MassBuild.size(s) : ""));
            } else Builder.run(p, s.mode);
        }
        return new ActionResult<ItemStack>(EnumActionResult.SUCCESS, stack);
    }

    @Override
    public void func_77624_a(ItemStack stack, EntityPlayer p, List<String> l, boolean adv) {
        l.add("§7左クリック：始点　右クリック：終点");
        l.add("§7空中を右クリック：設置　スニーク＋空中を右クリック：モード切替");
        l.add("§7スニーク＋ブロックを右クリック：置くブロックを選ぶ");
        l.add("§7スニーク＋左クリック：元に戻す");
        l.add("§7面延長モード：ブロックの面を右クリックで1層延ばす");
    }
}
