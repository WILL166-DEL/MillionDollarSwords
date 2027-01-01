package net.milliondollarswords.world;

import java.util.Set;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;

/** Where a player was, and in which game mode, before the mod moved them. Saved with the player. */
public record ReturnPoint(Identifier dimension, double x, double y, double z, float yaw, float pitch, int gameMode) {
	public static final Codec<ReturnPoint> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Identifier.CODEC.fieldOf("dimension").forGetter(ReturnPoint::dimension),
			Codec.DOUBLE.fieldOf("x").forGetter(ReturnPoint::x),
			Codec.DOUBLE.fieldOf("y").forGetter(ReturnPoint::y),
			Codec.DOUBLE.fieldOf("z").forGetter(ReturnPoint::z),
			Codec.FLOAT.fieldOf("yaw").forGetter(ReturnPoint::yaw),
			Codec.FLOAT.fieldOf("pitch").forGetter(ReturnPoint::pitch),
			Codec.INT.fieldOf("game_mode").forGetter(ReturnPoint::gameMode)
	).apply(instance, ReturnPoint::new));

	public static ReturnPoint of(ServerPlayer player) {
		return new ReturnPoint(player.level().dimension().identifier(), player.getX(), player.getY(), player.getZ(),
				player.getYRot(), player.getXRot(), player.gameMode.getGameModeForPlayer().getId());
	}

	public void restoreGameMode(ServerPlayer player) {
		player.setGameMode(GameType.byId(this.gameMode));
	}

	public void send(MinecraftServer server, ServerPlayer player) {
		ServerLevel level = server.getLevel(ResourceKey.create(Registries.DIMENSION, this.dimension));
		player.stopRiding();
		player.teleportTo(level == null ? server.overworld() : level, this.x, this.y, this.z, Set.of(), this.yaw, this.pitch, true);
		player.resetFallDistance();
		this.restoreGameMode(player);
	}
}
