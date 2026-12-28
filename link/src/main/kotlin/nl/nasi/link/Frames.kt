package nl.nasi.link

import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.InputStream
import java.io.OutputStream

/** Een bericht is vier bytes lengte en dan de inhoud. */
fun writeFrame(output: OutputStream, data: ByteArray) {
    DataOutputStream(output).run {
        writeInt(data.size)
        write(data)
        flush()
    }
}

/** Gooit bij een te groot of leeg bericht, zonder er geheugen voor te reserveren. */
fun readFrame(input: InputStream, max: Int): ByteArray {
    val stream = DataInputStream(input)
    val length = stream.readInt()
    if (length <= 0 || length > max) throw LinkException(LinkException.Reason.PROTOCOL)
    return ByteArray(length).also(stream::readFully)
}
