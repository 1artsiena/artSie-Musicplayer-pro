package com.example.player.midi

import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.pow

data class Sf2Zone(
  val keyLow: Int,
  val keyHigh: Int,
  val velLow: Int,
  val velHigh: Int,
  val sampleStart: Int,
  val sampleEnd: Int,
  val loopStart: Int,
  val loopEnd: Int,
  val loopEnabled: Boolean,
  val sampleRate: Int,
  val rootKey: Int,
  val pitchCorrectionCents: Int,
  val coarseTune: Int,
  val fineTune: Int,
  val scaleTuning: Int,
  val pan: Float, // -1.0 left .. +1.0 right
  val gainScale: Float,
  val attackSec: Float,
  val decaySec: Float,
  val sustainLevel: Float,
  val releaseSec: Float
)

class SoundFontBank private constructor(
  val name: String,
  val samples: ShortArray,
  private val presets: Map<Int, List<Sf2Zone>>
) {

  fun findZones(bank: Int, program: Int, note: Int, velocity: Int): List<Sf2Zone> {
    val exactKey = (bank shl 8) or program
    val list = presets[exactKey]
      ?: (if (bank == 128) presets[(128 shl 8) or 0] else presets[program])
      ?: (if (bank != 128) presets[0] else null)
      ?: return emptyList()

    return list.filter { z ->
      note in z.keyLow..z.keyHigh && velocity in z.velLow..z.velHigh
    }
  }

  companion object {
    private const val MAX_SF2_BYTES = 128L * 1024L * 1024L

    fun isValidSoundFontHeader(header: ByteArray): Boolean {
      return header.size >= 12 &&
        header[0] == 'R'.code.toByte() &&
        header[1] == 'I'.code.toByte() &&
        header[2] == 'F'.code.toByte() &&
        header[3] == 'F'.code.toByte() &&
        header[8] == 's'.code.toByte() &&
        header[9] == 'f'.code.toByte() &&
        header[10] == 'b'.code.toByte() &&
        header[11] == 'k'.code.toByte()
    }

    fun loadFromFile(file: File): SoundFontBank? {
      if (!file.exists() || !file.isFile || file.length() > MAX_SF2_BYTES || file.length() < 64L) {
        return null
      }
      return runCatching {
        RandomAccessFile(file, "r").use { raf ->
          val header = ByteArray(12)
          raf.readFully(header)
          if (!isValidSoundFontHeader(header)) return null

          val fileLen = file.length()
          var bankName = file.nameWithoutExtension
          var smplOffset = -1L
          var smplSize = 0
          val pdtaChunks = HashMap<String, ByteArray>()

          var pos = 12L
          val chunkHdr = ByteArray(8)
          val listType = ByteArray(4)

          while (pos + 8L <= fileLen) {
            raf.seek(pos)
            raf.readFully(chunkHdr)
            val id = String(chunkHdr, 0, 4, Charsets.US_ASCII)
            val size = ByteBuffer.wrap(chunkHdr, 4, 4).order(ByteOrder.LITTLE_ENDIAN).int.toLong() and 0xFFFFFFFFL
            val dataStart = pos + 8L
            val nextChunk = dataStart + size + (size and 1L)

            if (id == "LIST" && size >= 4L && dataStart + 4L <= fileLen) {
              raf.readFully(listType)
              val listId = String(listType, Charsets.US_ASCII)
              var subPos = dataStart + 4L
              val listEnd = (dataStart + size).coerceAtMost(fileLen)
              while (subPos + 8L <= listEnd) {
                raf.seek(subPos)
                raf.readFully(chunkHdr)
                val subId = String(chunkHdr, 0, 4, Charsets.US_ASCII)
                val subSize = ByteBuffer.wrap(chunkHdr, 4, 4).order(ByteOrder.LITTLE_ENDIAN).int.toLong() and 0xFFFFFFFFL
                val subDataStart = subPos + 8L
                val subEnd = (subDataStart + subSize).coerceAtMost(listEnd)
                val actualLen = (subEnd - subDataStart).toInt().coerceAtLeast(0)

                when {
                  listId == "INFO" && subId == "INAM" && actualLen > 0 -> {
                    val buf = ByteArray(actualLen)
                    raf.readFully(buf)
                    val parsedName = String(buf, Charsets.UTF_8).trimEnd('\u0000', ' ')
                    if (parsedName.isNotBlank()) bankName = parsedName
                  }
                  listId == "sdta" && subId == "smpl" && actualLen > 0 -> {
                    smplOffset = subDataStart
                    smplSize = actualLen
                  }
                  listId == "pdta" && actualLen > 0 -> {
                    val buf = ByteArray(actualLen)
                    raf.readFully(buf)
                    pdtaChunks[subId] = buf
                  }
                }
                subPos = subDataStart + subSize + (subSize and 1L)
              }
            }
            pos = nextChunk
          }

          if (smplOffset < 0L || smplSize < 4) return null
          val sampleCount = smplSize / 2
          val samples = ShortArray(sampleCount)
          val rawBytes = ByteArray(sampleCount * 2)
          raf.seek(smplOffset)
          raf.readFully(rawBytes)
          ByteBuffer.wrap(rawBytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(samples)

          val presets = parsePdta(pdtaChunks, sampleCount)
          if (presets.isEmpty()) return null
          SoundFontBank(name = bankName, samples = samples, presets = presets)
        }
      }.getOrNull()
    }

    private data class PresetHeader(val bank: Int, val program: Int, val bagNdx: Int)
    private data class BagEntry(val genNdx: Int)
    private data class GenEntry(val oper: Int, val amount: Int)
    private data class InstHeader(val bagNdx: Int)
    private data class SampleHeader(
      val start: Int,
      val end: Int,
      val startLoop: Int,
      val endLoop: Int,
      val sampleRate: Int,
      val originalPitch: Int,
      val pitchCorrection: Int,
      val sampleType: Int
    )

    private fun parsePdta(chunks: Map<String, ByteArray>, sampleCount: Int): Map<Int, List<Sf2Zone>> {
      val phdrRaw = chunks["phdr"] ?: return emptyMap()
      val pbagRaw = chunks["pbag"] ?: return emptyMap()
      val pgenRaw = chunks["pgen"] ?: return emptyMap()
      val instRaw = chunks["inst"] ?: return emptyMap()
      val ibagRaw = chunks["ibag"] ?: return emptyMap()
      val igenRaw = chunks["igen"] ?: return emptyMap()
      val shdrRaw = chunks["shdr"] ?: return emptyMap()

      val phdrBuf = ByteBuffer.wrap(phdrRaw).order(ByteOrder.LITTLE_ENDIAN)
      val phdrCount = phdrRaw.size / 38
      val presets = ArrayList<PresetHeader>(phdrCount)
      for (i in 0 until phdrCount) {
        val base = i * 38
        val preset = phdrBuf.getShort(base + 20).toInt() and 0xFFFF
        val bank = phdrBuf.getShort(base + 22).toInt() and 0xFFFF
        val bagNdx = phdrBuf.getShort(base + 24).toInt() and 0xFFFF
        presets.add(PresetHeader(bank, preset, bagNdx))
      }

      val pbag = parseBags(pbagRaw)
      val pgen = parseGens(pgenRaw)

      val instBuf = ByteBuffer.wrap(instRaw).order(ByteOrder.LITTLE_ENDIAN)
      val instCount = instRaw.size / 22
      val insts = ArrayList<InstHeader>(instCount)
      for (i in 0 until instCount) {
        val bagNdx = instBuf.getShort(i * 22 + 20).toInt() and 0xFFFF
        insts.add(InstHeader(bagNdx))
      }

      val ibag = parseBags(ibagRaw)
      val igen = parseGens(igenRaw)

      val shdrBuf = ByteBuffer.wrap(shdrRaw).order(ByteOrder.LITTLE_ENDIAN)
      val shdrCount = shdrRaw.size / 46
      val shdrs = ArrayList<SampleHeader>(shdrCount)
      for (i in 0 until shdrCount) {
        val base = i * 46
        val start = shdrBuf.getInt(base + 20).coerceIn(0, sampleCount)
        val end = shdrBuf.getInt(base + 24).coerceIn(start, sampleCount)
        val startLoop = shdrBuf.getInt(base + 28).coerceIn(start, end)
        val endLoop = shdrBuf.getInt(base + 32).coerceIn(startLoop, end)
        val rate = shdrBuf.getInt(base + 36).coerceIn(8000, 96000)
        val pitch = shdrBuf.get(base + 40).toInt() and 0xFF
        val corr = shdrBuf.get(base + 41).toInt()
        val type = shdrBuf.getShort(base + 44).toInt() and 0xFFFF
        shdrs.add(SampleHeader(start, end, startLoop, endLoop, rate, pitch, corr, type))
      }

      val presetMap = HashMap<Int, List<Sf2Zone>>()
      for (pIdx in 0 until (presets.size - 1)) {
        val ph = presets[pIdx]
        val nextPh = presets[pIdx + 1]
        val pBagStart = ph.bagNdx.coerceIn(0, pbag.lastIndex.coerceAtLeast(0))
        val pBagEnd = nextPh.bagNdx.coerceIn(pBagStart, pbag.lastIndex.coerceAtLeast(0))
        if (pBagStart >= pBagEnd) continue

        var globalPresetGens = emptyList<GenEntry>()
        val zones = ArrayList<Sf2Zone>()

        for (b in pBagStart until pBagEnd) {
          val gStart = pbag[b].genNdx.coerceIn(0, pgen.size)
          val gEnd = pbag[b + 1].genNdx.coerceIn(gStart, pgen.size)
          val gens = pgen.subList(gStart, gEnd)
          val instGen = gens.lastOrNull { it.oper == 41 }
          if (instGen == null) {
            if (b == pBagStart) globalPresetGens = gens
            continue
          }

          val instId = instGen.amount and 0xFFFF
          if (instId >= insts.size - 1) continue
          val iBagStart = insts[instId].bagNdx.coerceIn(0, ibag.lastIndex.coerceAtLeast(0))
          val iBagEnd = insts[instId + 1].bagNdx.coerceIn(iBagStart, ibag.lastIndex.coerceAtLeast(0))
          if (iBagStart >= iBagEnd) continue

          var globalInstGens = emptyList<GenEntry>()
          for (ib in iBagStart until iBagEnd) {
            val igStart = ibag[ib].genNdx.coerceIn(0, igen.size)
            val igEnd = ibag[ib + 1].genNdx.coerceIn(igStart, igen.size)
            val igens = igen.subList(igStart, igEnd)
            val sampleGen = igens.lastOrNull { it.oper == 53 }
            if (sampleGen == null) {
              if (ib == iBagStart) globalInstGens = igens
              continue
            }
            val sId = sampleGen.amount and 0xFFFF
            if (sId >= shdrs.size - 1) continue
            val sh = shdrs[sId]
            if (sh.end - sh.start < 4) continue
            // Skip right-channel ROM/linked duplicates if mono/left already covers it cleanly
            if (sh.sampleType == 2 && (sh.sampleType and 0x8000) == 0) {
              // keep right channel only at matched pan, or allow normal playback
            }

            zones.add(buildZone(sh, globalInstGens, igens, globalPresetGens, gens))
          }
        }

        if (zones.isNotEmpty()) {
          val key = (ph.bank shl 8) or ph.program
          presetMap[key] = zones
        }
      }
      return presetMap
    }

    private fun buildZone(
      sh: SampleHeader,
      globalInstGens: List<GenEntry>,
      instGens: List<GenEntry>,
      globalPresetGens: List<GenEntry>,
      presetGens: List<GenEntry>
    ): Sf2Zone {
      val instMap = HashMap<Int, Int>(16)
      for (g in globalInstGens) instMap[g.oper] = g.amount
      for (g in instGens) instMap[g.oper] = g.amount

      val presetMap = HashMap<Int, Int>(8)
      for (g in globalPresetGens) presetMap[g.oper] = g.amount
      for (g in presetGens) presetMap[g.oper] = g.amount

      fun rangePair(map: Map<Int, Int>, oper: Int): Pair<Int, Int> {
        val raw = map[oper] ?: return 0 to 127
        val lo = raw and 0xFF
        val hi = (raw ushr 8) and 0xFF
        return lo.coerceIn(0, 127) to hi.coerceIn(lo.coerceIn(0, 127), 127)
      }

      val (ikLo, ikHi) = rangePair(instMap, 43)
      val (pkLo, pkHi) = rangePair(presetMap, 43)
      val keyLo = maxOf(ikLo, pkLo)
      val keyHi = minOf(ikHi, pkHi).coerceAtLeast(keyLo)

      val (ivLo, ivHi) = rangePair(instMap, 44)
      val (pvLo, pvHi) = rangePair(presetMap, 44)
      val velLo = maxOf(ivLo, pvLo)
      val velHi = minOf(ivHi, pvHi).coerceAtLeast(velLo)

      fun signed16(v: Int): Int = v.toShort().toInt()

      val startOff = signed16(instMap[0] ?: 0) + signed16(instMap[4] ?: 0) * 32768
      val endOff = signed16(instMap[1] ?: 0) + signed16(instMap[12] ?: 0) * 32768
      val startLoopOff = signed16(instMap[2] ?: 0) + signed16(instMap[45] ?: 0) * 32768
      val endLoopOff = signed16(instMap[3] ?: 0) + signed16(instMap[50] ?: 0) * 32768

      val sStart = (sh.start + startOff).coerceIn(sh.start, sh.end - 1)
      val sEnd = (sh.end + endOff).coerceIn(sStart + 1, sh.end)
      val lStart = (sh.startLoop + startLoopOff).coerceIn(sStart, sEnd - 1)
      val lEnd = (sh.endLoop + endLoopOff).coerceIn(lStart + 1, sEnd)

      val sampleMode = (instMap[54] ?: 0) and 0x3
      val loopEnabled = (sampleMode == 1 || sampleMode == 3) && (lEnd - lStart >= 4)

      val overrideRoot = instMap[58]?.takeIf { it in 0..127 }
      val rootKey = overrideRoot ?: if (sh.originalPitch in 0..127) sh.originalPitch else 60

      val coarseTune = signed16(instMap[51] ?: 0) + signed16(presetMap[51] ?: 0)
      val fineTune = signed16(instMap[52] ?: 0) + signed16(presetMap[52] ?: 0)
      val scaleTuning = (instMap[56] ?: 100).coerceIn(0, 200)

      val panRaw = (signed16(instMap[17] ?: 0) + signed16(presetMap[17] ?: 0)).coerceIn(-500, 500)
      val pan = panRaw / 500f

      val attenCb = (signed16(instMap[48] ?: 0) + signed16(presetMap[48] ?: 0)).coerceIn(0, 960)
      val gainScale = (10.0.pow(-attenCb / 200.0)).toFloat().coerceIn(0.08f, 1.0f)

      fun timecentsToSec(oper: Int, defaultTc: Int): Float {
        val tc = signed16(instMap[oper] ?: defaultTc) + signed16(presetMap[oper] ?: 0)
        if (tc <= -11999) return 0.002f
        return (2.0.pow(tc / 1200.0)).toFloat().coerceIn(0.002f, 8.0f)
      }

      val attackSec = timecentsToSec(34, -12000)
      val decaySec = timecentsToSec(36, -12000)
      val releaseSec = timecentsToSec(38, -4000).coerceAtLeast(0.04f)
      val sustainCb = (signed16(instMap[37] ?: 0) + signed16(presetMap[37] ?: 0)).coerceIn(0, 1000)
      val sustainLevel = (10.0.pow(-sustainCb / 200.0)).toFloat().coerceIn(0.05f, 1.0f)

      return Sf2Zone(
        keyLow = keyLo,
        keyHigh = keyHi,
        velLow = velLo,
        velHigh = velHi,
        sampleStart = sStart,
        sampleEnd = sEnd,
        loopStart = lStart,
        loopEnd = lEnd,
        loopEnabled = loopEnabled,
        sampleRate = sh.sampleRate,
        rootKey = rootKey,
        pitchCorrectionCents = sh.pitchCorrection,
        coarseTune = coarseTune,
        fineTune = fineTune,
        scaleTuning = scaleTuning,
        pan = pan,
        gainScale = gainScale,
        attackSec = attackSec,
        decaySec = decaySec,
        sustainLevel = sustainLevel,
        releaseSec = releaseSec
      )
    }

    private fun parseBags(raw: ByteArray): List<BagEntry> {
      val buf = ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN)
      val count = raw.size / 4
      return List(count) { i ->
        BagEntry(genNdx = buf.getShort(i * 4).toInt() and 0xFFFF)
      }
    }

    private fun parseGens(raw: ByteArray): List<GenEntry> {
      val buf = ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN)
      val count = raw.size / 4
      return List(count) { i ->
        val oper = buf.getShort(i * 4).toInt() and 0xFFFF
        val amount = buf.getShort(i * 4 + 2).toInt() and 0xFFFF
        GenEntry(oper = oper, amount = amount)
      }
    }
  }
}
