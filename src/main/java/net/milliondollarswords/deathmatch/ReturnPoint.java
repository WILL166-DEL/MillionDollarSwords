package net.milliondollarswords.deathmatch;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.resources.Identifier;

/** Where a player was, and in which game mode, before the deathmatch took them. Saved with the player. */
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
}
