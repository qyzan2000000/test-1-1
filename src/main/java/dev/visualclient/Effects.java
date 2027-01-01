package dev.visualclient;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

import java.util.Random;

/** Particles and sounds, all local to your client. */
final class Effects {
    private static final Random RANDOM = new Random();
    private static boolean wasOnGround = true;
    private static LivingEntity target;
    private static long targetSince;
    private static int ticks;

    private static SimpleParticleType particle(int i) {
        return switch (Math.floorMod(i, Modules.PARTICLES.length)) {
            case 0 -> ParticleTypes.END_ROD;
            case 1 -> ParticleTypes.CRIT;
            case 2 -> ParticleTypes.ENCHANTED_HIT;
            case 3 -> ParticleTypes.HEART;
            case 4 -> ParticleTypes.FLAME;
            case 5 -> ParticleTypes.SOUL_FIRE_FLAME;
            case 6 -> ParticleTypes.CHERRY_LEAVES;
            case 7 -> ParticleTypes.FIREFLY;
            case 8 -> ParticleTypes.SNOWFLAKE;
            case 9 -> ParticleTypes.WHITE_ASH;
            case 10 -> ParticleTypes.HAPPY_VILLAGER;
            case 11 -> ParticleTypes.NOTE;
            case 12 -> ParticleTypes.TOTEM_OF_UNDYING;
            default -> ParticleTypes.PORTAL;
        };
    }

    private static void sound(String name) {
        Module m = Modules.get(name);
        if (!m.on) return;
        SoundEvent event = switch (m.pick("Sound")) {
            case 0 -> SoundEvents.UI_BUTTON_CLICK.value();
            case 1 -> SoundEvents.NOTE_BLOCK_PLING.value();
            case 2 -> SoundEvents.EXPERIENCE_ORB_PICKUP;
            case 3 -> SoundEvents.AMETHYST_BLOCK_CHIME;
            case 4 -> SoundEvents.ARROW_HIT_PLAYER;
            default -> SoundEvents.ANVIL_LAND;
        };
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(event, m.get("Pitch"), m.get("Volume")));
    }

    private static void burst(ClientLevel level, Entity e, SimpleParticleType type, int amount) {
        for (int i = 0; i < amount; i++) {
            level.addParticle(type, e.getX(), e.getY() + e.getBbHeight() * 0.6, e.getZ(),
                    RANDOM.nextGaussian() * 0.18, RANDOM.nextGaussian() * 0.18, RANDOM.nextGaussian() * 0.18);
        }
    }

    static void hit(ClientLevel level, Entity entity) {
        Module m = Modules.get("Hit Particles");
        if (m.on) burst(level, entity, particle(m.pick("Type")), m.pick("Amount"));
        sound("Hit Sound");
        if (entity instanceof LivingEntity living) {
            target = living;
            targetSince = System.currentTimeMillis();
        }
    }

    private static void ring(ClientLevel level, LocalPlayer p, SimpleParticleType type, double radius,
                             double height, int points, double spread) {
        for (int i = 0; i < points; i++) {
            double a = Math.PI * 2 * i / points;
            level.addParticle(type, p.getX() + Math.cos(a) * radius, p.getY() + height, p.getZ() + Math.sin(a) * radius,
                    Math.cos(a) * spread, 0, Math.sin(a) * spread);
        }
    }

    static void tick(Minecraft mc) {
        LocalPlayer p = mc.player;
        ClientLevel level = mc.level;
        if (mc.isPaused()) return;
        ticks++;

        if (target != null) {
            if (target.isDeadOrDying()) {
                Module m = Modules.get("Kill Effect");
                if (m.on) burst(level, target, particle(m.pick("Type")), m.pick("Amount"));
                sound("Kill Sound");
                target = null;
            } else if (System.currentTimeMillis() - targetSince > 5000) {
                target = null;
            }
        }

        Module m = Modules.get("Jump Circles");
        if (m.on && wasOnGround && !p.onGround() && p.getDeltaMovement().y > 0) {
            ring(level, p, particle(m.pick("Type")), m.get("Radius"), 0.05, m.pick("Points"), 0.04);
        }
        wasOnGround = p.onGround();

        double dx = p.getX() - p.xOld;
        double dz = p.getZ() - p.zOld;
        boolean moving = dx * dx + dz * dz > 0.005;
        m = Modules.get("Trail");
        if (m.on && moving) {
            for (int i = 0; i < m.pick("Amount"); i++) {
                level.addParticle(particle(m.pick("Type")), p.getX() + RANDOM.nextGaussian() * 0.08,
                        p.getY() + 0.15, p.getZ() + RANDOM.nextGaussian() * 0.08, 0, 0, 0);
            }
        }
        m = Modules.get("Footsteps");
        if (m.on && moving && p.onGround() && ticks % 5 == 0) {
            level.addParticle(particle(m.pick("Type")), p.getX(), p.getY() + 0.05, p.getZ(), 0, 0.02, 0);
        }
        m = Modules.get("Halo");
        if (m.on && !mc.options.getCameraType().isFirstPerson() && ticks % 3 == 0) {
            ring(level, p, particle(m.pick("Type")), m.get("Radius"), p.getBbHeight() + 0.35, 10, 0);
        }
        m = Modules.get("Aura");
        if (m.on) {
            for (int i = 0; i < m.pick("Amount"); i++) {
                level.addParticle(particle(m.pick("Type")), p.getX() + RANDOM.nextGaussian() * 0.6,
                        p.getY() + RANDOM.nextDouble() * 1.8, p.getZ() + RANDOM.nextGaussian() * 0.6, 0, 0.01, 0);
            }
        }
        m = Modules.get("Ambience");
        if (m.on) {
            double range = m.get("Range");
            for (int i = 0; i < m.pick("Amount"); i++) {
                level.addParticle(particle(m.pick("Type")), p.getX() + (RANDOM.nextDouble() * 2 - 1) * range,
                        p.getY() + RANDOM.nextDouble() * 8, p.getZ() + (RANDOM.nextDouble() * 2 - 1) * range, 0, 0, 0);
            }
        }
    }
}
