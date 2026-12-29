package nl.nasi.app.data.nas

/** Leest in grote blokken, zodat een speler niet voor elk klein stukje naar de NAS hoeft. */
class BlockReader(
    val size: Long,
    private val source: (position: Long, buffer: ByteArray, offset: Int, length: Int) -> Int,
    private val blockSize: Int = DEFAULT_BLOCK,
) {
    private var block = ByteArray(0)
    private var blockStart = 0L
    private var blockLength = 0

    constructor(file: NasFile, blockSize: Int = DEFAULT_BLOCK) : this(file.size, file::read, blockSize)

    /** Geeft het aantal gelezen bytes, of -1 aan het einde. */
    fun read(position: Long, buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        if (position >= size) return -1
        if (position < blockStart || position >= blockStart + blockLength) fill(position)
        if (blockLength == 0) return -1
        val start = (position - blockStart).toInt()
        val count = minOf(length, blockLength - start)
        block.copyInto(buffer, offset, start, start + count)
        return count
    }

    private fun fill(position: Long) {
        if (block.isEmpty()) block = ByteArray(blockSize)
        val wanted = minOf(blockSize.toLong(), size - position).toInt()
        blockStart = position
        blockLength = 0
        while (blockLength < wanted) {
            val read = source(position + blockLength, block, blockLength, wanted - blockLength)
            if (read <= 0) break
            blockLength += read
        }
    }

    companion object {
        const val DEFAULT_BLOCK = 512 * 1024
    }
}
