package net.milliondollarswords.item;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import net.milliondollarswords.config.ModConfig;
import net.milliondollarswords.deathmatch.Deathmatch;

/** Server-side ability code. Nothing here ever breaks blocks or starts fires. */
public final class SwordAbilities {
	/** Stops spam-clicking from triggering heavy on-hit effects more than about twice a second. */
	private static final int HIT_EFFECT_INTERVAL = 9;
	private static final Map<UUID, Long> LAST_HIT_EFFECT = new HashMap<>();

	private SwordAbilities() {
	}

	static void clear() {
		LAST_HIT_EFFECT.clear();
	}

	// ---------------------------------------------------------------- right-click

	/** @return false when the ability could not be used, so no cooldown is charged */
	public static boolean activate(SwordTier tier, ServerLevel level, ServerPlayer player) {
		if (Deathmatch.isHoldingFire(player)) {
			player.sendOverlayMessage(Component.translatable("deathmatch.milliondollarswords.hold_fire"));
			return false;
		}

		float damage = (float) ModConfig.sword(tier).abilityDamage;

		return switch (tier) {
			case TWIG -> twigHop(level, player);
			case SLIME -> slimeLeap(level, player);
			case SPEEDY -> speedRush(level, player);
			case VENOM -> venomCloud(level, player, damage);
			case TNT -> tntBlast(level, player, damage);
			case FROST -> frostNova(level, player, damage);
			case STORM -> stormStrike(level, player, damage);
			case INFERNO -> fireBreath(level, player, damage);
			case VOID -> voidDash(level, player, damage);
			case SOUL -> soulDrain(level, player, damage);
			case METEOR -> blackHole(level, player, damage);
			case TIDAL -> tidalWave(level, player, damage);
			case DRAGON -> dragonRoar(level, player, damage);
			case GODSLAYER -> groundSlam(level, player, damage);
			case MILLION -> player.isShiftKeyDown() ? lightningStorm(level, player, damage) : moneyBeam(level, player, damage);
		};
	}

	private static boolean twigHop(ServerLevel level, ServerPlayer player) {
		push(player, 0.0, 0.55, 0.0);
		Fx.sound(level, player.position(), "entity.slime.jump", 1.0F, 1.4F);
		Fx.burst(level, ParticleTypes.CLOUD, player.position(), 8, 0.2, 0.02);
		return true;
	}

	private static boolean speedRush(ServerLevel level, ServerPlayer player) {
		player.addEffect(new MobEffectInstance(MobEffects.SPEED, 100, 2));
		Fx.sound(level, player.position(), "entity.breeze.jump", 0.8F, 1.3F);
		Fx.burst(level, ParticleTypes.ELECTRIC_SPARK, middle(player), 25, 0.4, 0.3);
		return true;
	}

	private static boolean tntBlast(ServerLevel level, ServerPlayer player, float damage) {
		Vec3 center = aim(level, player, 20.0);
		Fx.line(level, ParticleTypes.SMOKE, player.getEyePosition().add(player.getLookAngle()), center, 0.5);
		blast(level, player, center, 4.5, damage, 0.95);
		return true;
	}

	private static boolean stormStrike(ServerLevel level, ServerPlayer player, float damage) {
		List<LivingEntity> targets = nearest(level, player, player.position(), 14.0, 6);

		if (targets.isEmpty()) {
			player.sendOverlayMessage(Component.translatable("message.milliondollarswords.no_targets"));
			return false;
		}

		for (LivingEntity target : targets) {
			strike(level, player, target, damage);
		}

		Fx.sound(level, player.position(), "item.trident.thunder", 1.0F, 1.2F);
		return true;
	}

	private static boolean voidDash(ServerLevel level, ServerPlayer player, float damage) {
		Vec3 start = player.position();
		Vec3 look = player.getLookAngle();
		Vec3 end = start;

		// Walk forward in small steps and stop at the last spot where the player fits.
		for (double distance = 0.5; distance <= 12.0; distance += 0.5) {
			Vec3 offset = look.scale(distance);

			AABB box = player.getBoundingBox().move(offset);

			if (!level.noCollision(player, box) || !level.getWorldBorder().isWithinBounds(box)) {
				break;
			}

			end = start.add(offset);
		}

		if (end.distanceTo(start) < 1.5) {
			player.sendOverlayMessage(Component.translatable("message.milliondollarswords.no_room"));
			return false;
		}

		Vec3 up = new Vec3(0.0, 1.0, 0.0);
		Vec3 slashStart = start.add(up);
		Vec3 slashEnd = end.add(up);
		player.teleportTo(end.x, end.y, end.z);
		player.resetFallDistance();

		for (LivingEntity target : alongLine(level, player, slashStart, slashEnd, 1.6)) {
			hurt(level, player, target, damage);
			Fx.burst(level, ParticleTypes.SWEEP_ATTACK, middle(target), 2, 0.3, 0.0);
		}

		Fx.line(level, Fx.dust(0xB45CFF, 1.4F), slashStart, slashEnd, 0.25);
		Fx.line(level, ParticleTypes.REVERSE_PORTAL, slashStart, slashEnd, 0.4);
		Fx.sound(level, start, "entity.enderman.teleport", 1.0F, 1.3F);
		Fx.sound(level, end, "entity.player.attack.sweep", 1.0F, 0.7F);
		return true;
	}

	private static boolean blackHole(ServerLevel level, ServerPlayer player, float damage) {
		Vec3 center = aim(level, player, 28.0).add(0.0, 1.5, 0.0);
		int pullTicks = 50;
		int fallTicks = 12;
		Fx.sound(level, center, "block.portal.trigger", 1.0F, 1.6F);

		AbilityScheduler.run(level, player, pullTicks + 1, tick -> {
			if (tick == pullTicks) {
				blast(level, player, center, 7.0, damage, 1.3);
				Fx.burst(level, ParticleTypes.LAVA, center, 40, 1.5, 0.2);
				Fx.burst(level, ParticleTypes.FLAME, center, 120, 1.0, 0.35);
				return;
			}

			double spin = tick * 0.35;
			double radius = 4.0 - 3.2 * tick / pullTicks;
			Fx.ring(level, Fx.dust(0xFF8A1F, 1.6F), center, radius, 14, spin);
			Fx.ring(level, ParticleTypes.PORTAL, center, radius + 1.5, 10, -spin);
			Fx.burst(level, Fx.dust(0x120018, 3.0F), center, 10, 0.35, 0.0);

			for (LivingEntity target : around(level, player, center, 11.0)) {
				Vec3 toCenter = center.subtract(middle(target));
				double distance = toCenter.length();
				Vec3 speed = distance < 0.7 ? Vec3.ZERO : toCenter.normalize().scale(Math.min(0.55, distance * 0.25));
				Vec3 change = speed.subtract(target.getDeltaMovement());
				push(target, change.x, change.y, change.z);
				target.resetFallDistance();
			}

			// The meteor drops in during the last few ticks.
			int untilImpact = pullTicks - tick;

			if (untilImpact <= fallTicks) {
				Vec3 meteor = center.add(untilImpact * 0.8, untilImpact * 1.8, 0.0);
				Fx.burst(level, ParticleTypes.FLAME, meteor, 35, 0.5, 0.03);
				Fx.burst(level, ParticleTypes.LARGE_SMOKE, meteor, 15, 0.5, 0.02);
			}

			if (untilImpact == fallTicks) {
				Fx.sound(level, center, "entity.wither.shoot", 1.5F, 0.5F);
			}
		});
		return true;
	}

	private static boolean slimeLeap(ServerLevel level, ServerPlayer player) {
		Vec3 look = player.getLookAngle();
		push(player, look.x * 1.1, 1.0, look.z * 1.1);
		Fx.sound(level, player.position(), "entity.slime.jump", 1.2F, 0.7F);
		Fx.burst(level, Fx.dust(0x7BE05A, 1.8F), player.position(), 40, 0.5, 0.1);

		// Slime is soft: no fall damage until the jump is over.
		AbilityScheduler.run(level, player, 70, tick -> {
			player.resetFallDistance();

			if (tick < 25) {
				Fx.burst(level, Fx.dust(0xB9FF8C, 1.3F), player.position(), 3, 0.2, 0.0);
			}
		});
		return true;
	}

	private static boolean venomCloud(ServerLevel level, ServerPlayer player, float damage) {
		Vec3 center = aim(level, player, 16.0);
		Fx.line(level, Fx.dust(0x8BFF3A, 1.2F), player.getEyePosition().add(player.getLookAngle()), center, 0.4);
		Fx.sound(level, center, "entity.llama.spit", 1.2F, 0.6F);

		AbilityScheduler.run(level, player, 80, tick -> {
			Fx.burst(level, Fx.dust(tick % 2 == 0 ? 0x8BFF3A : 0x3E7A1A, 2.4F), center.add(0.0, 0.6, 0.0), 12, 1.7, 0.0);

			if (tick % 16 == 0) {
				for (LivingEntity target : around(level, player, center, 4.0)) {
					hurt(level, player, target, damage);
					target.addEffect(new MobEffectInstance(MobEffects.POISON, 80, 1));
				}
			}
		});
		return true;
	}

	private static boolean frostNova(ServerLevel level, ServerPlayer player, float damage) {
		Vec3 center = player.position();

		for (LivingEntity target : around(level, player, center, 8.0)) {
			hurt(level, player, target, damage);
			target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 120, 4));
			target.setTicksFrozen(200);
			Fx.burst(level, ParticleTypes.SNOWFLAKE, middle(target), 20, 0.4, 0.05);
		}

		for (int i = 1; i <= 8; i++) {
			Fx.ring(level, i % 2 == 0 ? ParticleTypes.SNOWFLAKE : Fx.dust(0xA8E6FF, 1.8F), center.add(0.0, 0.3, 0.0), i, i * 7, i * 0.2);
		}

		Fx.sound(level, center, "block.glass.break", 1.4F, 0.6F);
		Fx.sound(level, center, "entity.player.hurt_freeze", 1.2F, 0.7F);
		return true;
	}

	private static boolean fireBreath(ServerLevel level, ServerPlayer player, float damage) {
		Vec3 look = player.getLookAngle();
		Vec3 mouth = player.getEyePosition().add(look.scale(0.8)).add(0.0, -0.3, 0.0);
		cone(level, player, 10.0, 0.75).forEach(target -> {
			hurt(level, player, target, damage);
			target.igniteForSeconds(6.0F);
			launch(target, player.position(), 0.5, 0.25);
		});

		for (int i = 0; i < 20; i++) {
			double distance = i * 0.5;
			Fx.burst(level, ParticleTypes.FLAME, mouth.add(look.scale(distance)), 7, 0.08 + distance * 0.13, 0.02);

			if (i % 4 == 3) {
				Fx.burst(level, ParticleTypes.LAVA, mouth.add(look.scale(distance)), 2, distance * 0.1, 0.0);
			}
		}

		Fx.sound(level, mouth, "entity.blaze.shoot", 1.2F, 0.6F);
		Fx.sound(level, mouth, "item.firecharge.use", 1.0F, 0.7F);
		return true;
	}

	private static boolean soulDrain(ServerLevel level, ServerPlayer player, float damage) {
		List<LivingEntity> targets = nearest(level, player, player.position(), 10.0, 8);

		if (targets.isEmpty()) {
			player.sendOverlayMessage(Component.translatable("message.milliondollarswords.no_targets"));
			return false;
		}

		for (LivingEntity target : targets) {
			hurt(level, player, target, damage);
			player.heal(2.0F);
			Fx.line(level, ParticleTypes.SOUL_FIRE_FLAME, middle(target), middle(player), 0.5);
			Fx.burst(level, ParticleTypes.SOUL, middle(target), 12, 0.3, 0.05);
		}

		Fx.ring(level, Fx.dust(0x3FF0E0, 1.8F), player.position().add(0.0, 0.2, 0.0), 2.0, 30, 0.0);
		Fx.sound(level, player.position(), "particle.soul_escape", 2.0F, 0.7F);
		Fx.sound(level, player.position(), "entity.wither.ambient", 0.6F, 1.5F);
		return true;
	}

	private static boolean tidalWave(ServerLevel level, ServerPlayer player, float damage) {
		Vec3 look = player.getLookAngle();
		Vec3 flat = new Vec3(look.x, 0.0, look.z);
		Vec3 forward = flat.length() < 0.01 ? new Vec3(0.0, 0.0, 1.0) : flat.normalize();
		Vec3 side = new Vec3(-forward.z, 0.0, forward.x);
		Vec3 start = player.position();
		Set<LivingEntity> soaked = new HashSet<>();
		Fx.sound(level, start, "entity.generic.splash", 1.6F, 0.6F);
		Fx.sound(level, start, "item.trident.riptide_3", 1.0F, 0.8F);

		AbilityScheduler.run(level, player, 22, tick -> {
			Vec3 front = start.add(forward.scale(1.5 + tick * 0.9));

			for (int i = -6; i <= 6; i++) {
				double height = 2.4 - Math.abs(i) * 0.22;
				Vec3 foot = front.add(side.scale(i * 0.6));

				for (double y = 0.2; y < height; y += 0.5) {
					Fx.burst(level, Fx.dust(y > height - 0.6 ? 0xE8FBFF : 0x35B6D8, 2.2F), foot.add(0.0, y, 0.0), 1, 0.1, 0.0);
				}

				Fx.burst(level, ParticleTypes.SPLASH, foot.add(0.0, height, 0.0), 2, 0.2, 0.1);
			}

			for (LivingEntity target : around(level, player, front.add(0.0, 1.0, 0.0), 4.0)) {
				push(target, forward.x * 0.35, 0.12, forward.z * 0.35);

				if (soaked.add(target)) {
					hurt(level, player, target, damage);
					target.clearFire();
				}
			}
		});
		return true;
	}

	private static boolean dragonRoar(ServerLevel level, ServerPlayer player, float damage) {
		Vec3 eye = player.getEyePosition();
		Vec3 end = blockHit(level, player, 26.0);

		for (LivingEntity target : alongLine(level, player, eye, end, 1.8)) {
			hurt(level, player, target, damage);
			launch(target, player.position(), 0.8, 0.5);
		}

		Vec3 look = player.getLookAngle();
		Vec3 start = eye.add(look);
		int steps = (int) (end.distanceTo(start) / 0.45);

		// Two strands of dragon fire twisting around each other.
		for (int i = 0; i < steps; i++) {
			Vec3 pos = start.add(look.scale(i * 0.45));
			double angle = i * 0.5;
			Fx.burst(level, Fx.dust(0xE84DFF, 2.0F), pos.add(Math.cos(angle) * 0.6, Math.sin(angle) * 0.6, Math.sin(angle) * 0.6), 1, 0.05, 0.0);
			Fx.burst(level, Fx.dust(0x6B2A9A, 2.0F), pos.add(-Math.cos(angle) * 0.6, -Math.sin(angle) * 0.6, -Math.sin(angle) * 0.6), 1, 0.05, 0.0);
			Fx.burst(level, ParticleTypes.REVERSE_PORTAL, pos, 1, 0.2, 0.02);
		}

		blast(level, player, end, 5.0, damage * 0.6F, 0.9);
		Fx.sound(level, eye, "entity.ender_dragon.growl", 1.2F, 1.1F);
		Fx.sound(level, eye, "entity.ender_dragon.shoot", 1.0F, 0.8F);
		return true;
	}

	private static boolean groundSlam(ServerLevel level, ServerPlayer player, float damage) {
		Vec3 center = player.position();

		for (LivingEntity target : around(level, player, center, 10.0)) {
			hurt(level, player, target, damage);
			launch(target, center, 0.6, 1.0);
		}

		for (int i = 1; i <= 5; i++) {
			Fx.ring(level, Fx.dust(0xFFD84D, 2.0F), center.add(0.0, 0.2, 0.0), i * 2.0, i * 12, 0.0);
			Fx.ring(level, ParticleTypes.SOUL_FIRE_FLAME, center.add(0.0, 0.4, 0.0), i * 2.0 - 0.8, i * 8, 0.3);
		}

		Fx.burst(level, ParticleTypes.EXPLOSION_EMITTER, center, 1, 0.0, 0.0);
		Fx.sound(level, center, "item.mace.smash_ground_heavy", 2.0F, 0.6F);
		Fx.sound(level, center, "entity.wither.spawn", 0.5F, 1.4F);
		return true;
	}

	private static boolean moneyBeam(ServerLevel level, ServerPlayer player, float damage) {
		Vec3 eye = player.getEyePosition();
		Vec3 start = eye.add(player.getLookAngle());
		Vec3 end = blockHit(level, player, 48.0);
		int bolts = 0;

		for (LivingEntity target : alongLine(level, player, eye, end, 1.5)) {
			hurt(level, player, target, damage);
			launch(target, player.position(), 1.1, 0.5);

			if (bolts++ < 5) {
				Fx.lightning(level, target.position());
			}
		}

		Fx.line(level, Fx.dust(0x55FF7F, 2.2F), start, end, 0.3);
		Fx.line(level, Fx.dust(0xFFD21F, 1.2F), start, end, 0.45);
		Fx.line(level, ParticleTypes.END_ROD, start, end, 0.8);
		blast(level, player, end, 5.0, damage * 0.5F, 0.9);
		Fx.sound(level, start, "entity.warden.sonic_boom", 1.2F, 1.4F);
		Fx.sound(level, start, "entity.ender_dragon.growl", 0.5F, 1.8F);
		return true;
	}

	private static boolean lightningStorm(ServerLevel level, ServerPlayer player, float damage) {
		Fx.sound(level, player.position(), "entity.evoker.prepare_attack", 1.5F, 0.6F);

		AbilityScheduler.run(level, player, 80, tick -> {
			Vec3 center = player.position();
			Fx.ring(level, Fx.dust(0x55FF7F, 1.5F), center.add(0.0, 0.2, 0.0), 16.0, 24, tick * 0.08);

			if (tick % 8 != 0) {
				return;
			}

			List<LivingEntity> targets = nearest(level, player, center, 16.0, 6);

			for (LivingEntity target : targets) {
				strike(level, player, target, damage * 0.5F);
			}

			// Keep the show going even with nothing left to hit.
			if (targets.isEmpty()) {
				double angle = level.getRandom().nextDouble() * Math.PI * 2.0;
				double distance = 5.0 + level.getRandom().nextDouble() * 11.0;
				Fx.lightning(level, center.add(Math.cos(angle) * distance, 0.0, Math.sin(angle) * distance));
			}
		});
		return true;
	}

	// ---------------------------------------------------------------- on hit

	public static void onHit(SwordTier tier, ServerLevel level, ServerPlayer player, LivingEntity target) {
		// Same rule vanilla uses for the falling part of a critical hit.
		boolean critical = player.fallDistance > 0.0 && !player.onGround();

		switch (tier) {
			case TWIG -> {
				launch(target, player.position(), 1.6, 0.45);
				Fx.sound(level, target.position(), "entity.chicken.hurt", 1.0F, 1.5F);
				Fx.burst(level, ParticleTypes.POOF, middle(target), 6, 0.2, 0.05);
			}
			case SLIME -> {
				launch(target, player.position(), 0.9, 0.7);
				Fx.sound(level, target.position(), "entity.slime.squish", 1.0F, 1.0F);
				Fx.burst(level, Fx.dust(0x7BE05A, 1.5F), middle(target), 15, 0.3, 0.1);
			}
			case VENOM -> {
				target.addEffect(new MobEffectInstance(MobEffects.POISON, 100, 1));
				Fx.burst(level, Fx.dust(0x8BFF3A, 1.3F), middle(target), 12, 0.3, 0.0);
			}
			case FROST -> {
				target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 2));
				Fx.burst(level, ParticleTypes.SNOWFLAKE, middle(target), 15, 0.3, 0.05);
			}
			case INFERNO -> {
				target.igniteForSeconds(4.0F);
				Fx.burst(level, ParticleTypes.FLAME, middle(target), 18, 0.3, 0.06);
			}
			case SOUL -> {
				player.heal(1.5F);
				Fx.burst(level, ParticleTypes.SOUL, middle(target), 8, 0.3, 0.05);
			}
			case TIDAL -> {
				launch(target, player.position(), 0.9, 0.4);
				Fx.burst(level, ParticleTypes.SPLASH, middle(target), 40, 0.5, 0.2);
				Fx.sound(level, target.position(), "entity.generic.splash", 0.6F, 1.3F);
			}
			case DRAGON -> {
				if (ready(level, player)) {
					sweep(level, player, target, 3.5, (float) ModConfig.sword(tier).damage * 0.5F, 0xE84DFF);
				}
			}
			case SPEEDY -> Fx.burst(level, ParticleTypes.CRIT, middle(target), 6, 0.3, 0.2);
			case TNT -> {
				if (ready(level, player)) {
					launch(target, player.position(), 0.5, 0.75);
					Fx.burst(level, ParticleTypes.EXPLOSION, middle(target), 1, 0.0, 0.0);
					Fx.sound(level, target.position(), "entity.generic.explode", 0.5F, 1.6F);
				}
			}
			case STORM -> {
				if (critical && ready(level, player)) {
					strike(level, player, target, (float) ModConfig.sword(tier).abilityDamage);
				}
			}
			case VOID -> Fx.burst(level, ParticleTypes.REVERSE_PORTAL, middle(target), 20, 0.3, 0.1);
			case METEOR -> Fx.burst(level, ParticleTypes.FLAME, middle(target), 20, 0.3, 0.08);
			case GODSLAYER -> {
				if (ready(level, player)) {
					sweep(level, player, target, 5.0, (float) ModConfig.sword(tier).damage * 0.6F, 0xFFD84D);
					Fx.sound(level, target.position(), "block.anvil.land", 0.4F, 0.6F);
				}
			}
			case MILLION -> {
				if (ready(level, player)) {
					sweep(level, player, target, 7.0, (float) ModConfig.sword(tier).damage * 0.6F, 0x55FF7F);
					Fx.lightning(level, target.position());
					Fx.burst(level, ParticleTypes.TOTEM_OF_UNDYING, middle(target), 40, 0.4, 0.4);
				}
			}
		}
	}

	private static boolean ready(ServerLevel level, ServerPlayer player) {
		long now = level.getGameTime();
		Long last = LAST_HIT_EFFECT.get(player.getUUID());

		// "now < last" covers moving to a world with an earlier clock.
		if (last != null && now >= last && now - last < HIT_EFFECT_INTERVAL) {
			return false;
		}

		LAST_HIT_EFFECT.put(player.getUUID(), now);
		return true;
	}

	private static void sweep(ServerLevel level, ServerPlayer player, LivingEntity hit, double radius, float damage, int color) {
		for (LivingEntity target : around(level, player, hit.position(), radius)) {
			if (target != hit) {
				hurt(level, player, target, damage);
				launch(target, player.position(), 0.7, 0.35);
			}

			Fx.burst(level, ParticleTypes.SWEEP_ATTACK, middle(target), 1, 0.0, 0.0);
		}

		Fx.ring(level, Fx.dust(color, 1.6F), middle(hit), radius, 40, 0.0);
		Fx.sound(level, hit.position(), "entity.player.attack.sweep", 1.0F, 0.6F);
	}

	// ---------------------------------------------------------------- building blocks

	/** An explosion made only of damage, knockback, particles and sound, so terrain is always safe. */
	private static void blast(ServerLevel level, ServerPlayer player, Vec3 center, double radius, float damage, double lift) {
		for (LivingEntity target : around(level, player, center, radius)) {
			double falloff = 1.0 - 0.5 * Math.min(1.0, middle(target).distanceTo(center) / radius);
			hurt(level, player, target, (float) (damage * falloff));
			launch(target, center, 0.7 * falloff, lift * falloff);
		}

		Fx.burst(level, ParticleTypes.EXPLOSION_EMITTER, center, 1, 0.0, 0.0);
		Fx.burst(level, ParticleTypes.LARGE_SMOKE, center, 25, radius * 0.3, 0.05);
		Fx.sound(level, center, "entity.generic.explode", 1.6F, 0.9F);
	}

	private static void strike(ServerLevel level, ServerPlayer player, LivingEntity target, float damage) {
		Fx.lightning(level, target.position());
		Fx.burst(level, ParticleTypes.ELECTRIC_SPARK, middle(target), 25, 0.4, 0.4);
		hurt(level, player, target, damage);
	}

	/** Player damage, so kills count for loot, XP, stats and money. */
	private static void hurt(ServerLevel level, ServerPlayer player, LivingEntity target, float damage) {
		if (damage > 0.0F) {
			target.hurtServer(level, level.damageSources().playerAttack(player), damage);
		}
	}

	private static void launch(LivingEntity target, Vec3 from, double strength, double lift) {
		Vec3 away = target.position().subtract(from);
		Vec3 flat = new Vec3(away.x, 0.0, away.z);
		Vec3 direction = flat.length() < 0.01 ? Vec3.ZERO : flat.normalize().scale(strength);
		push(target, direction.x, lift, direction.z);
	}

	private static void push(LivingEntity target, double x, double y, double z) {
		target.push(x, y, z);

		// Players simulate their own movement, so they have to be told directly.
		if (target instanceof ServerPlayer serverPlayer) {
			serverPlayer.connection.send(new ClientboundSetEntityMotionPacket(serverPlayer));
		}
	}

	private static Vec3 middle(LivingEntity entity) {
		return entity.position().add(0.0, entity.getBbHeight() * 0.5, 0.0);
	}

	/** The point where the player's view meets a block, or the full range if it meets nothing. */
	private static Vec3 blockHit(ServerLevel level, ServerPlayer player, double range) {
		Vec3 start = player.getEyePosition();
		Vec3 end = start.add(player.getLookAngle().scale(range));
		return level.clip(new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player)).getLocation();
	}

	/** Like {@link #blockHit} but stops at the first valid mob in the way. */
	private static Vec3 aim(ServerLevel level, ServerPlayer player, double range) {
		Vec3 start = player.getEyePosition();
		Vec3 end = blockHit(level, player, range);
		List<LivingEntity> targets = alongLine(level, player, start, end, 0.3);
		return targets.isEmpty() ? end : middle(targets.get(0));
	}

	/** Valid targets whose hitbox, grown by width, touches the line. Nearest to the start first. */
	private static List<LivingEntity> alongLine(ServerLevel level, ServerPlayer player, Vec3 start, Vec3 end, double width) {
		List<LivingEntity> found = new ArrayList<>();

		for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, new AABB(start, end).inflate(width + 1.0))) {
			AABB box = entity.getBoundingBox().inflate(width);
			Optional<Vec3> hit = box.clip(start, end);

			if (isTarget(player, entity) && (hit.isPresent() || box.contains(start))) {
				found.add(entity);
			}
		}

		found.sort(Comparator.comparingDouble(entity -> entity.position().distanceToSqr(start)));
		return found;
	}

	/** Valid targets in front of the player. width is how closely they must line up with the view, from 0 (half the world) to 1. */
	private static List<LivingEntity> cone(ServerLevel level, ServerPlayer player, double range, double width) {
		List<LivingEntity> found = around(level, player, player.position(), range);
		Vec3 eye = player.getEyePosition();
		Vec3 look = player.getLookAngle();
		found.removeIf(entity -> {
			Vec3 to = middle(entity).subtract(eye);
			return to.length() > 1.5 && to.normalize().dot(look) < width;
		});
		return found;
	}

	private static List<LivingEntity> around(ServerLevel level, ServerPlayer player, Vec3 center, double radius) {
		List<LivingEntity> found = new ArrayList<>();

		for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, new AABB(center, center).inflate(radius))) {
			if (isTarget(player, entity) && middle(entity).distanceTo(center) <= radius + entity.getBbWidth()) {
				found.add(entity);
			}
		}

		return found;
	}

	private static List<LivingEntity> nearest(ServerLevel level, ServerPlayer player, Vec3 center, double radius, int limit) {
		List<LivingEntity> found = around(level, player, center, radius);
		found.sort(Comparator.comparingDouble(entity -> entity.position().distanceToSqr(center)));
		return found.size() > limit ? found.subList(0, limit) : found;
	}

	private static boolean isTarget(ServerPlayer owner, LivingEntity entity) {
		if (entity == owner || !entity.isAlive() || entity.isSpectator() || entity instanceof ArmorStand || owner.isAlliedTo(entity)) {
			return false;
		}

		if (entity instanceof Player player) {
			return ModConfig.get().abilitiesAffectPlayers || Deathmatch.areFighting(owner, player);
		}

		return !(ModConfig.get().protectPets && entity instanceof TamableAnimal pet && pet.isTame());
	}
}
