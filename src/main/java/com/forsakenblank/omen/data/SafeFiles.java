package com.forsakenblank.omen.data;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;

/** Writes and sets aside files in a way that never loses what was in them. */
final class SafeFiles {
	private SafeFiles() {
	}

	/** Writes to another file first, so that a crash never leaves half a file. */
	static void write(Path path, byte[] content) throws IOException {
		Files.createDirectories(path.getParent());
		Path temporary = path.resolveSibling(path.getFileName() + ".tmp");

		try (FileChannel channel = FileChannel.open(temporary, StandardOpenOption.CREATE, StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING)) {
			ByteBuffer bytes = ByteBuffer.wrap(content);

			while (bytes.hasRemaining()) {
				channel.write(bytes);
			}

			channel.force(true);
		}

		try {
			Files.move(temporary, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
		} catch (AtomicMoveNotSupportedException e) {
			Files.move(temporary, path, StandardCopyOption.REPLACE_EXISTING);
		}
	}

	/** Renames a file that cannot be read, so that nothing overwrites it. Gives the new name. */
	static Path keepBroken(Path path) throws IOException {
		Path broken = path.resolveSibling(path.getFileName() + ".broken");

		if (Files.exists(broken)) {
			broken = path.resolveSibling(path.getFileName() + "." + System.currentTimeMillis() + ".broken");
		}

		return Files.move(path, broken);
	}
}
