package net.milliondollarswords.world;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.zip.GZIPInputStream;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.serialization.Codec;

import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;

import net.milliondollarswords.MillionDollarSwords;

/** A build made by tools/make_builds.py. Big ones are placed a little every tick so the game does not freeze. */
public final class Blueprint {
	/** Raise this when a build changes, so worlds that already have the old one get the new one. */
	private static final int VERSION = 1;
	/** Skipping onPlace keeps pumpkin heads from summoning golems and fire from starting to spread. */
	private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_SKIP_ON_PLACE;
	private static final AttachmentType<Integer> BUILT_VERSION = AttachmentRegistry.create(
			MillionDollarSwords.id("built_version"), builder -> builder.persistent(Codec.INT));

	private final BlockState[] palette;
	private final short[] data;
	private int next;

	private Blueprint(BlockState[] palette, short[] data) {
		this.palette = palette;
		this.data = data;
	}

	/** Makes sure the saved-data type exists before any world loads. */
	static void initialize() {
	}

	public static Blueprint load(String name) {
		try (InputStream file = Blueprint.class.getResourceAsStream("/blueprints/" + name + ".bin");
				DataInputStream in = new DataInputStream(new GZIPInputStream(file))) {
			BlockState[] palette = new BlockState[in.readUnsignedShort()];

			for (int i = 0; i < palette.length; i++) {
				String text = new String(in.readNBytes(in.readUnsignedShort()), java.nio.charset.StandardCharsets.UTF_8);

				try {
					palette[i] = BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK, text, false).blockState();
				} catch (CommandSyntaxException e) {
					// A renamed vanilla block should leave a hole, not break the world.
					MillionDollarSwords.LOGGER.error("Blueprint {} uses an unknown block: {}", name, text);
					palette[i] = Blocks.AIR.defaultBlockState();
				}
			}

			short[] data = new short[in.readInt() * 4];

			for (int i = 0; i < data.length; i++) {
				data[i] = in.readShort();
			}

			return new Blueprint(palette, data);
		} catch (IOException e) {
			throw new IllegalStateException("Could not read blueprint " + name, e);
		}
	}

	/** @return true once everything is placed */
	public boolean place(ServerLevel level, BlockPos origin, int limit) {
		int end = (int) Math.min(this.data.length, this.next + limit * 4L);

		for (; this.next < end; this.next += 4) {
			BlockPos pos = origin.offset(this.data[this.next], this.data[this.next + 1], this.data[this.next + 2]);
			level.setBlock(pos, this.palette[this.data[this.next + 3]], FLAGS);
		}

		return this.next >= this.data.length;
	}

	int differences(ServerLevel level, BlockPos origin) {
		int count = 0;

		for (int i = 0; i < this.data.length; i += 4) {
			BlockPos pos = origin.offset(this.data[i], this.data[i + 1], this.data[i + 2]);

			if (!level.getBlockState(pos).is(this.palette[this.data[i + 3]].getBlock())) {
				count++;

				if (count <= 12) {
					MillionDollarSwords.LOGGER.warn("{} should be {} but is {}", pos, this.palette[this.data[i + 3]], level.getBlockState(pos));
				}
			}
		}

		return count;
	}

	static boolean isBuilt(ServerLevel level) {
		return level.getAttachedOrElse(BUILT_VERSION, 0) >= VERSION;
	}

	static void markBuilt(ServerLevel level) {
		level.setAttached(BUILT_VERSION, VERSION);
	}
}
