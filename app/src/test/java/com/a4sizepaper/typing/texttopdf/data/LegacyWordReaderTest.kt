package com.a4sizepaper.typing.texttopdf.data

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class LegacyWordReaderTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test fun readsCompressedAndUnicodeWordText() {
        for ((index, text) in listOf("Café", "मेरा दस्तावेज़").withIndex()) {
            val result = LegacyWordReader.read(fixture(text, compressed = index == 0))
            val paragraph = result.content.getJSONArray("content").getJSONObject(0)
            assertEquals(text, paragraph.getJSONArray("content").getJSONObject(0).getString("text"))
        }
    }

    @Test fun keepsTheFirstTwentyThousandParagraphs() {
        val result = LegacyWordReader.read(fixture("x\r".repeat(20_001), compressed = true))
        assertEquals(20_000, result.content.getJSONArray("content").length())
        assertTrue(result.warnings.any { it.contains("20,000") })
    }

    private fun fixture(text: String, compressed: Boolean): File {
        val sectorSize = 512
        val textOffset = 512
        val tableSize = 4096
        val encoded = text.toByteArray(if (compressed) charset("windows-1252") else Charsets.UTF_16LE)
        val wordSectors = maxOf(8, (textOffset + encoded.size + sectorSize - 1) / sectorSize)
        val firstWordSector = 2
        val firstTableSector = firstWordSector + wordSectors
        val tableSectors = tableSize / sectorSize
        val bytes = ByteBuffer.allocate((1 + firstTableSector + tableSectors) * sectorSize)
            .order(ByteOrder.LITTLE_ENDIAN)

        bytes.put(byteArrayOf(0xd0.toByte(), 0xcf.toByte(), 0x11, 0xe0.toByte(), 0xa1.toByte(), 0xb1.toByte(), 0x1a, 0xe1.toByte()))
        bytes.putShort(24, 0x003e)
        bytes.putShort(26, 3)
        bytes.putShort(28, 0xfffe.toShort())
        bytes.putShort(30, 9)
        bytes.putShort(32, 6)
        bytes.putInt(44, 1)
        bytes.putInt(48, 0)
        bytes.putInt(56, 4096)
        bytes.putInt(60, -2)
        bytes.putInt(68, -2)
        for (index in 0 until 109) bytes.putInt(76 + 4 * index, if (index == 0) 1 else -1)

        fun directory(index: Int, name: String, type: Byte, start: Int, size: Int, right: Int, child: Int) {
            val offset = sectorSize + index * 128
            val nameBytes = (name + '\u0000').toByteArray(Charsets.UTF_16LE)
            bytes.position(offset)
            bytes.put(nameBytes)
            bytes.putShort(offset + 64, nameBytes.size.toShort())
            bytes.put(offset + 66, type)
            bytes.put(offset + 67, 1)
            bytes.putInt(offset + 68, -1)
            bytes.putInt(offset + 72, right)
            bytes.putInt(offset + 76, child)
            bytes.putInt(offset + 116, start)
            bytes.putInt(offset + 120, size)
        }
        directory(0, "Root Entry", 5, -2, 0, -1, 1)
        directory(1, "WordDocument", 2, firstWordSector, wordSectors * sectorSize, -1, -1)
        directory(2, "0Table", 2, firstTableSector, tableSize, -1, -1)
        bytes.putInt(sectorSize + 128 + 68, 2)

        for (sector in 0 until 128) {
            val next = when (sector) {
                0, firstTableSector - 1, firstTableSector + tableSectors - 1 -> -2
                1 -> -3
                in firstWordSector until firstTableSector + tableSectors -> sector + 1
                else -> -1
            }
            bytes.putInt(sectorSize * 2 + sector * 4, next)
        }

        val word = (1 + firstWordSector) * sectorSize
        bytes.putShort(word, 0xa5ec.toShort())
        bytes.putInt(word + 76, text.length)
        bytes.putInt(word + 418, 0)
        bytes.putInt(word + 422, 21)
        bytes.position(word + textOffset)
        bytes.put(encoded)

        val table = (1 + firstTableSector) * sectorSize
        bytes.put(table, 2)
        bytes.putInt(table + 1, 16)
        bytes.putInt(table + 5, 0)
        bytes.putInt(table + 9, text.length)
        bytes.putInt(table + 15, if (compressed) 0x40000000 or (textOffset * 2) else textOffset)
        return temporary.newFile().apply { writeBytes(bytes.array()) }
    }
}
