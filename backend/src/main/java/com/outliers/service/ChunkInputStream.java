package com.outliers.service;

import com.outliers.repository.FileChunkRepository;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NonNull;

import java.io.InputStream;

@RequiredArgsConstructor
class ChunkInputStream extends InputStream {
    private static final int END = -1;

    private final FileChunkRepository fileChunkRepository;
    private final String fileId;
    private final long size;
    private final int chunkSize;
    private long position;
    private int loadedIndex = END;
    private byte[] loaded;

    @Override
    public int read() {
        byte[] single = new byte[1];
        return read(single, 0, 1) == END ? END : Byte.toUnsignedInt(single[0]);
    }

    @Override
    public int read(byte @NonNull [] target, int offset, int length) {
        if (length == 0) {
            return 0;
        }
        if (position >= size) {
            return END;
        }
        int index = (int) (position / chunkSize);
        if (index != loadedIndex) {
            loaded = fileChunkRepository.find(fileId, index);
            loadedIndex = index;
        }
        int from = (int) (position % chunkSize);
        int count = Math.min(length, loaded.length - from);
        if (count <= 0) {
            return END;
        }
        System.arraycopy(loaded, from, target, offset, count);
        position += count;
        return count;
    }

    @Override
    public long skip(long count) {
        long target = Math.min(size, position + Math.max(0, count));
        long skipped = target - position;
        position = target;
        return skipped;
    }
}
