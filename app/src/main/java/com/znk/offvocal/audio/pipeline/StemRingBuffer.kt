package com.znk.offvocal.audio.pipeline

/**
 * Bounded circular RAM buffer holding separated stereo stems (instrumental + vocals).
 * Zero disk cache is used; older audio is overwritten once consumed.
 */
class StemRingBuffer(capacityFrames: Int) {
    private val capacity = capacityFrames.coerceAtLeast(1024)
    private val instL = FloatArray(capacity)
    private val instR = FloatArray(capacity)
    private val vocL = FloatArray(capacity)
    private val vocR = FloatArray(capacity)

    private var readPos = 0
    private var writePos = 0
    private var count = 0

    @Synchronized
    fun capacityFrames(): Int = capacity

    @Synchronized
    fun availableToRead(): Int = count

    @Synchronized
    fun availableToWrite(): Int = capacity - count

    @Synchronized
    fun clear() {
        readPos = 0
        writePos = 0
        count = 0
    }

    @Synchronized
    fun write(
        srcInstL: FloatArray,
        srcInstR: FloatArray,
        srcVocL: FloatArray,
        srcVocR: FloatArray,
        frames: Int
    ): Int {
        val toWrite = minOf(frames, capacity - count)
        if (toWrite <= 0) return 0
        for (i in 0 until toWrite) {
            instL[writePos] = srcInstL[i]
            instR[writePos] = srcInstR[i]
            vocL[writePos] = srcVocL[i]
            vocR[writePos] = srcVocR[i]
            writePos = (writePos + 1) % capacity
        }
        count += toWrite
        return toWrite
    }

    @Synchronized
    fun readInto(
        dstInstL: FloatArray,
        dstInstR: FloatArray,
        dstVocL: FloatArray,
        dstVocR: FloatArray,
        maxFrames: Int
    ): Int {
        val toRead = minOf(maxFrames, count)
        if (toRead <= 0) return 0
        for (i in 0 until toRead) {
            dstInstL[i] = instL[readPos]
            dstInstR[i] = instR[readPos]
            dstVocL[i] = vocL[readPos]
            dstVocR[i] = vocR[readPos]
            readPos = (readPos + 1) % capacity
        }
        count -= toRead
        return toRead
    }
}
