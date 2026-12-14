package com.latexoutbreak.entity.brain;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.control.MoveControl;

/**
 * Minecraft's own steering with one fault mended. A vanilla mob that jumps keeps its heading until it lands, and
 * one that jumps while swimming never lands: it sails on in a straight line, past whatever it was after. This one
 * goes back to steering as soon as it finds itself afloat.
 */
public class BeastMoveControl extends MoveControl {
    public BeastMoveControl(Mob mob) {
        super(mob);
    }

    @Override
    public void tick() {
        if (operation == Operation.JUMPING && !mob.onGround() && (mob.isInWater() || mob.isInLava())) operation = Operation.MOVE_TO;
        super.tick();
    }
}
