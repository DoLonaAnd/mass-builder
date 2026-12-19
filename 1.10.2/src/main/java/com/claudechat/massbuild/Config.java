package com.claudechat.massbuild;

import java.io.File;
import net.minecraftforge.common.config.Configuration;

public final class Config {
    /** Max blocks per operation (0 = unlimited). */
    public static int maxBlocks = 0;
    /** Max blocks for one face-extend click (0 = unlimited). */
    public static int extendMax = 4096;
    /** Blocks placed per server tick (bigger = faster, but heavier). */
    public static int perTick = 4096;
    /** Undo steps kept per player. */
    public static int history = 10;
    private static Configuration cfg;

    static void load(File f) {
        cfg = new Configuration(f);
        maxBlocks = Math.max(0, cfg.get("general", "max_blocks", maxBlocks, "Max blocks per operation. 0 = unlimited.").getInt());
        extendMax = Math.max(0, cfg.get("general", "extend_max", extendMax, "Max blocks for one face-extend click. 0 = unlimited.").getInt());
        perTick = Math.max(1, cfg.get("general", "blocks_per_tick", perTick, "Blocks placed per server tick.").getInt());
        history = Math.max(1, cfg.get("general", "undo_history", history, "Undo steps kept per player.").getInt());
        cfg.save();
    }

    static void setMax(int v) {
        maxBlocks = Math.max(0, v);
        if (cfg != null) { cfg.get("general", "max_blocks", 0).set(maxBlocks); cfg.save(); }
    }
}
