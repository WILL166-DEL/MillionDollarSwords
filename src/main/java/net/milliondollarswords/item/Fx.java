package net.milliondollarswords.item;

import java.util.List;

import it.unimi.dsi.fastutil.ints.IntList;

import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.FireworkExplosion;
import net.minecraft.world.item.component.Fireworks;
import net.minecraft.world.phys.Vec3;

/** Particles, sounds, lightning and fireworks. Everything here is vanilla, so no extra assets are needed. */
public final class Fx {
	private Fx() {
	}

	/** @param sound a vanilla sound id such as "entity.lightning_bolt.thunder" */
	public static void sound(ServerLevel level, Vec3 pos, String sound, float volume, float pitch) {
		Holder<SoundEvent> event = Holder.direct(SoundEvent.createVariableRangeEvent(Identifier.withDefaultNamespace(sound)));
		level.playSound(null, pos.x, pos.y, pos.z, event, SoundSource.PLAYERS, volume, pitch);
	}

	public static void burst(ServerLevel level, ParticleOptions particle, Vec3 pos, int count, double spread, double speed) {
		level.sendParticles(particle, pos.x, pos.y, pos.z, count, spread, spread, spread, speed);
	}

	public static ParticleOptions dust(int color, float size) {
		return new DustParticleOptions(color, size);
	}

	public static void line(ServerLevel level, ParticleOptions particle, Vec3 from, Vec3 to, double spacing) {
		Vec3 path = to.subtract(from);
		int steps = Math.max(1, (int) (path.length() / spacing));

		for (int i = 0; i <= steps; i++) {
			Vec3 pos = from.add(path.scale((double) i / steps));
			level.sendParticles(particle, pos.x, pos.y, pos.z, 1, 0.0, 0.0, 0.0, 0.0);
		}
	}

	/** A flat ring on the ground. Angle is in radians and lets callers spin the ring. */
	public static void ring(ServerLevel level, ParticleOptions particle, Vec3 center, double radius, int points, double angle) {
		for (int i = 0; i < points; i++) {
			double a = angle + Math.PI * 2.0 * i / points;
			level.sendParticles(particle, center.x + Math.cos(a) * radius, center.y, center.z + Math.sin(a) * radius, 1, 0.0, 0.0, 0.0, 0.0);
		}
	}

	/** Lightning that flashes and booms but never starts fires, burns drops or charges creepers. */
	public static void lightning(ServerLevel level, Vec3 pos) {
		LightningBolt bolt = EntityTypes.LIGHTNING_BOLT.create(level, EntitySpawnReason.TRIGGERED);

		if (bolt != null) {
			bolt.setPos(pos);
			bolt.setVisualOnly(true);
			level.addFreshEntity(bolt);
		}
	}

	public static void firework(ServerLevel level, Vec3 pos, int color, int fade) {
		ItemStack rocket = new ItemStack(Items.FIREWORK_ROCKET);
		rocket.set(DataComponents.FIREWORKS, new Fireworks(1, List.of(
				new FireworkExplosion(FireworkExplosion.Shape.LARGE_BALL, IntList.of(color), IntList.of(fade), true, true))));
		level.addFreshEntity(new FireworkRocketEntity(level, pos.x, pos.y, pos.z, rocket));
	}
}
