package com.deceptiondetector.audio

class AudioWindowBuffer(private val maxSize: Int) {
    private var buffer = ShortArray(0)

    fun append(data: ShortArray) {
        val newBuffer = ShortArray(buffer.size + data.size)
        System.arraycopy(buffer, 0, newBuffer, 0, buffer.size)
        System.arraycopy(data, 0, newBuffer, buffer.size, data.size)
        
        buffer = if (newBuffer.size > maxSize) {
            newBuffer.copyOfRange(newBuffer.size - maxSize, newBuffer.size)
        } else {
            newBuffer
        }
    }

    fun currentSize() = buffer.size

    fun snapshot() = buffer.copyOf()

    fun clear() {
        buffer = ShortArray(0)
    }
}