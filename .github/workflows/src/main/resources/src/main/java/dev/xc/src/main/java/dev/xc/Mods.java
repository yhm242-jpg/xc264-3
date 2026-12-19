package dev.xc;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.Map;

public class Mods {
    public abstract static class Mod {
        public boolean on;
        void set(Minecraft mc, boolean v) { on = v; if (v) enable(mc); else disable(mc); }
        void enable(Minecraft mc) {}
        void disable(Minecraft mc) {}
        abstract void tick(Minecraft mc);
    }

    static void register(Map<String, Mod> m) {
        m.put("fly", new Fly());
        m.put("killaura", new KillAura());
        m.put("tpaura", new TpAura());
        m.put("clicktp", new ClickTp());
        m.put("airjump", new AirJump());
        m.put("nofall", new NoFall());
        m.put("scaffold", new Scaffold());
        m.put("god", new God());
    }

    static LivingEntity nearest(Minecraft mc, double range) {
        LocalPlayer p = mc.player;
        return mc.level.getEntities(p, p.getBoundingBox().inflate(range),
                        e -> e instanceof LivingEntity le && le.isAlive() && e != p)
                .stream().map(e -> (LivingEntity) e)
                .filter(e -> e.distanceTo(p) <= range)
                .min(Comparator.comparingDouble(e -> e.distanceTo(p))).orElse(null);
    }

    static void face(LocalPlayer p, Vec3 t) {
        Vec3 eye = p.getEyePosition();
        double dx = t.x - eye.x, dy = t.y - eye.y, dz = t.z - eye.z;
        double h = Math.sqrt(dx * dx + dz * dz);
        p.setYRot((float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0));
        p.setXRot((float) -Math.toDegrees(Math.atan2(dy, h)));
    }

    static void hit(Minecraft mc, Entity e) {
        if (mc.player.getAttackStrengthScale(0f) < 1f) return;
        mc.gameMode.attack(mc.player, e);
        mc.player.swing(InteractionHand.MAIN_HAND);
    }

    static class Fly extends Mod {
        void tick(Minecraft mc) {
            LocalPlayer p = mc.player;
            double s = 0.6;
            Vec3 look = p.getLookAngle();
            double x = 0, y = 0, z = 0;
            if (mc.options.keyUp.isDown()) { x += look.x * s; z += look.z * s; }
            if (mc.options.keyDown.isDown()) { x -= look.x * s; z -= look.z * s; }
            if (mc.options.keyJump.isDown()) y += s;
            if (mc.options.keyShift.isDown()) y -= s;
            p.setDeltaMovement(x, y, z);
            p.resetFallDistance();
        }
    }

    static class KillAura extends Mod {
        void tick(Minecraft mc) {
            LivingEntity t = nearest(mc, 4.0);
            if (t == null) return;
            face(mc.player, t.getEyePosition());
            hit(mc, t);
        }
    }

    static class TpAura extends Mod {
        void tick(Minecraft mc) {
            LivingEntity t = nearest(mc, 9.0);
            if (t == null) return;
            if (t.distanceTo(mc.player) > 3.0) {
                Vec3 back = t.getLookAngle().scale(-1.5);
                mc.player.setPos(t.getX() + back.x, t.getY(), t.getZ() + back.z);
            }
            face(mc.player, t.getEyePosition());
            hit(mc, t);
        }
    }

    static class ClickTp extends Mod {
        boolean was;
        void tick(Minecraft mc) {
            boolean d = mc.options.keyUse.isDown();
            if (d && !was) {
                HitResult r = mc.player.pick(100.0, 0f, false);
                if (r instanceof BlockHitResult b && r.getType() == HitResult.Type.BLOCK) {
                    BlockPos up = b.getBlockPos().above();
                    mc.player.setPos(up.getX() + 0.5, up.getY(), up.getZ() + 0.5);
                }
            }
            was = d;
        }
    }

    static class AirJump extends Mod {
        int cd;
        void tick(Minecraft mc) {
            LocalPlayer p = mc.player;
            if (cd > 0) cd--;
            if (mc.options.keyJump.isDown() && !p.onGround() && cd == 0) {
                Vec3 v = p.getDeltaMovement();
                p.setDeltaMovement(v.x, 0.42, v.z);
                cd = 6;
            }
        }
    }

    static class NoFall extends Mod {
        void tick(Minecraft mc) {
            if (mc.player.fallDistance > 2.0) { mc.player.setOnGround(true); mc.player.resetFallDistance(); }
        }
    }

    static class Scaffold extends Mod {
        void tick(Minecraft mc) {
            LocalPlayer p = mc.player;
            BlockPos below = p.blockPosition().below();
            if (!mc.level.getBlockState(below).isAir()) return;
            int slot = -1;
            for (int i = 0; i < 9; i++) {
                ItemStack s = p.getInventory().getItem(i);
                if (s.getItem() instanceof BlockItem) { slot = i; break; }
            }
            if (slot < 0) return;
            p.getInventory().setSelectedSlot(slot);
            for (Direction d : new Direction[]{Direction.DOWN, Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST}) {
                BlockPos n = below.relative(d);
                if (mc.level.getBlockState(n).isAir()) continue;
                Direction face = d.getOpposite();
                Vec3 hitPos = Vec3.atCenterOf(n).add(face.getStepX() * 0.5, face.getStepY() * 0.5, face.getStepZ() * 0.5);
                mc.gameMode.useItemOn(p, InteractionHand.MAIN_HAND, new BlockHitResult(hitPos, face, n, false));
                p.swing(InteractionHand.MAIN_HAND);
                return;
            }
        }
    }

    static class God extends Mod {
        void tick(Minecraft mc) {
            var server = mc.getSingleplayerServer();
            if (server == null) return;
            var id = mc.player.getUUID();
            server.execute(() -> {
                ServerPlayer sp = server.getPlayerList().getPlayer(id);
                if (sp == null) return;
                sp.setHealth(sp.getMaxHealth());
                sp.getFoodData().setFoodLevel(20);
                sp.clearFire();
            });
        }
    }
}
