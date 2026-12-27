package com.example.data.media

import android.graphics.Bitmap
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import kotlin.math.abs

/**
 * Pure-Kotlin unrestricted GIF89a animated encoder with NeuQuant 256-color quantization
 * and LZW compression. Produces infinite/counted looping GIFs with zero paywalls or watermarks.
 */
class AnimatedGifEncoder(
    private val repeatCount: Int = 0, // 0 = infinite loop, -1 = no loop
    private val sampleFactor: Int = 10, // 1 (slowest/best) .. 30 (fastest); 10 balances speed & crispness
) {
    private var width = 0
    private var height = 0
    private var started = false
    private var firstFrame = true
    private lateinit var output: OutputStream
    private var pixels: IntArray = IntArray(0)
    private var indexedPixels: ByteArray = ByteArray(0)
    private var colorTab: ByteArray = ByteArray(0)
    private var colorDepth = 8
    private var palSize = 7

    fun start(outputFile: File, width: Int, height: Int) {
        outputFile.parentFile?.mkdirs()
        start(BufferedOutputStream(FileOutputStream(outputFile)), width, height)
    }

    fun start(stream: OutputStream, width: Int, height: Int) {
        this.width = width
        this.height = height
        this.output = stream
        this.firstFrame = true
        this.pixels = IntArray(width * height)
        this.indexedPixels = ByteArray(width * height)
        // GIF89a header
        writeString("GIF89a")
        started = true
    }

    fun addFrame(bitmap: Bitmap, delayMs: Int) {
        check(started) { "AnimatedGifEncoder.start() must be called before addFrame()." }
        val frameBitmap = if (bitmap.width == width && bitmap.height == height) {
            bitmap
        } else {
            Bitmap.createScaledBitmap(bitmap, width, height, true)
        }
        try {
            frameBitmap.getPixels(pixels, 0, width, 0, 0, width, height)
            analyzePixels()
            if (firstFrame) {
                writeLogicalScreenDescriptor()
                writePalette()
                if (repeatCount >= 0) {
                    writeNetscapeExt()
                }
            }
            writeGraphicControlExt(delayMs)
            writeImageDescriptor()
            if (!firstFrame) {
                writePalette()
            }
            writePixelsLzw()
            firstFrame = false
        } finally {
            if (frameBitmap !== bitmap) {
                frameBitmap.recycle()
            }
        }
    }

    fun finish() {
        if (!started) return
        started = false
        try {
            output.write(0x3B) // GIF trailer
            output.flush()
        } finally {
            output.close()
        }
    }

    private fun analyzePixels() {
        val len = pixels.size
        val rgb = ByteArray(len * 3)
        var j = 0
        for (i in 0 until len) {
            val c = pixels[i]
            rgb[j++] = (c and 0xFF).toByte() // B
            rgb[j++] = ((c shr 8) and 0xFF).toByte() // G
            rgb[j++] = ((c shr 16) and 0xFF).toByte() // R
        }
        val nq = NeuQuant(rgb, rgb.size, sampleFactor.coerceIn(1, 30))
        colorTab = nq.process()
        // Convert BGR triplets back to RGB for GIF palette
        var k = 0
        while (k < colorTab.size) {
            val temp = colorTab[k]
            colorTab[k] = colorTab[k + 2]
            colorTab[k + 2] = temp
            k += 3
        }
        var p = 0
        for (i in 0 until len) {
            val b = rgb[p++].toInt() and 0xFF
            val g = rgb[p++].toInt() and 0xFF
            val r = rgb[p++].toInt() and 0xFF
            indexedPixels[i] = nq.map(b, g, r).toByte()
        }
        colorDepth = 8
        palSize = 7
    }

    private fun writeLogicalScreenDescriptor() {
        writeShort(width)
        writeShort(height)
        output.write(0x80 or 0x70 or palSize) // Global color table flag + 8-bit color res + size
        output.write(0) // Background color index
        output.write(0) // Pixel aspect ratio
    }

    private fun writePalette() {
        output.write(colorTab, 0, colorTab.size)
        val pad = 3 * 256 - colorTab.size
        for (i in 0 until pad) {
            output.write(0)
        }
    }

    private fun writeNetscapeExt() {
        output.write(0x21)
        output.write(0xFF)
        output.write(11)
        writeString("NETSCAPE2.0")
        output.write(3)
        output.write(1)
        writeShort(repeatCount)
        output.write(0)
    }

    private fun writeGraphicControlExt(delayMs: Int) {
        val delayCs = (delayMs.coerceAtLeast(20) / 10)
        output.write(0x21)
        output.write(0xF9)
        output.write(4)
        output.write(0) // No transparency, disposal = none
        writeShort(delayCs)
        output.write(0)
        output.write(0)
    }

    private fun writeImageDescriptor() {
        output.write(0x2C)
        writeShort(0)
        writeShort(0)
        writeShort(width)
        writeShort(height)
        if (firstFrame) {
            output.write(0)
        } else {
            output.write(0x80 or palSize)
        }
    }

    private fun writePixelsLzw() {
        LzwEncoder(width, height, indexedPixels, colorDepth).encode(output)
    }

    private fun writeShort(value: Int) {
        output.write(value and 0xFF)
        output.write((value shr 8) and 0xFF)
    }

    private fun writeString(s: String) {
        for (ch in s) {
            output.write(ch.code)
        }
    }
}

private class NeuQuant(
    private val thepic: ByteArray,
    private val lengthcount: Int,
    private val samplefac: Int,
) {
    private val netsize = 256
    private val prime1 = 499
    private val prime2 = 491
    private val prime3 = 487
    private val prime4 = 503
    private val minpicturebytes = 3 * prime4
    private val maxnetpos = netsize - 1
    private val netbiasshift = 4
    private val ncycles = 100
    private val intbiasshift = 16
    private val intbias = 1 shl intbiasshift
    private val gammashift = 10
    private val betashift = 10
    private val beta = intbias shr betashift
    private val betagamma = intbias shl (gammashift - betashift)
    private val initrad = netsize shr 3
    private val radiusbiasshift = 6
    private val radiusbias = 1 shl radiusbiasshift
    private val initradius = initrad * radiusbias
    private val radiusdec = 30
    private val alphabiasshift = 10
    private val initalpha = 1 shl alphabiasshift
    private val radbiasshift = 8
    private val radbias = 1 shl radbiasshift
    private val alpharadbshift = alphabiasshift + radbiasshift
    private val alpharadbias = 1 shl alpharadbshift

    private val network = Array(netsize) { IntArray(4) }
    private val netindex = IntArray(256)
    private val bias = IntArray(netsize)
    private val freq = IntArray(netsize)
    private val radpower = IntArray(initrad)

    init {
        for (i in 0 until netsize) {
            val p = network[i]
            val v = (i shl (netbiasshift + 8)) / netsize
            p[0] = v
            p[1] = v
            p[2] = v
            freq[i] = intbias / netsize
            bias[i] = 0
        }
    }

    fun process(): ByteArray {
        learn()
        unbiasnet()
        inxbuild()
        return colorMap()
    }

    private fun colorMap(): ByteArray {
        val map = ByteArray(3 * netsize)
        val index = IntArray(netsize)
        for (i in 0 until netsize) {
            index[network[i][3]] = i
        }
        var k = 0
        for (i in 0 until netsize) {
            val j = index[i]
            map[k++] = network[j][0].toByte()
            map[k++] = network[j][1].toByte()
            map[k++] = network[j][2].toByte()
        }
        return map
    }

    private fun inxbuild() {
        var previouscol = 0
        var startpos = 0
        for (i in 0 until netsize) {
            val p = network[i]
            var smallpos = i
            var smallval = p[1]
            for (j in i + 1 until netsize) {
                val q = network[j]
                if (q[1] < smallval) {
                    smallpos = j
                    smallval = q[1]
                }
            }
            val q = network[smallpos]
            if (i != smallpos) {
                var j = q[0]; q[0] = p[0]; p[0] = j
                j = q[1]; q[1] = p[1]; p[1] = j
                j = q[2]; q[2] = p[2]; p[2] = j
                j = q[3]; q[3] = p[3]; p[3] = j
            }
            if (smallval != previouscol) {
                netindex[previouscol] = (startpos + i) shr 1
                for (j in previouscol + 1 until smallval) {
                    netindex[j] = i
                }
                previouscol = smallval
                startpos = i
            }
        }
        netindex[previouscol] = (startpos + maxnetpos) shr 1
        for (j in previouscol + 1 until 256) {
            netindex[j] = maxnetpos
        }
    }

    private fun learn() {
        val effSample = if (lengthcount < minpicturebytes) 1 else samplefac
        val alphadec = 30 + ((effSample - 1) / 3)
        var pix = 0
        val samplepixels = lengthcount / (3 * effSample)
        var delta = (samplepixels / ncycles).coerceAtLeast(1)
        var alpha = initalpha
        var radius = initradius
        var rad = radius shr radiusbiasshift
        if (rad <= 1) rad = 0
        for (i in 0 until rad) {
            radpower[i] = alpha * (((rad * rad - i * i) * radbias) / (rad * rad))
        }
        val step = when {
            lengthcount < minpicturebytes -> 3
            lengthcount % prime1 != 0 -> 3 * prime1
            lengthcount % prime2 != 0 -> 3 * prime2
            lengthcount % prime3 != 0 -> 3 * prime3
            else -> 3 * prime4
        }
        var i = 0
        while (i < samplepixels) {
            val b = (thepic[pix].toInt() and 0xFF) shl netbiasshift
            val g = (thepic[pix + 1].toInt() and 0xFF) shl netbiasshift
            val r = (thepic[pix + 2].toInt() and 0xFF) shl netbiasshift
            val j = contest(b, g, r)
            altersingle(alpha, j, b, g, r)
            if (rad != 0) alterneigh(rad, j, b, g, r)
            pix += step
            if (pix >= lengthcount) pix -= lengthcount
            i++
            if (i % delta == 0) {
                alpha -= alpha / alphadec
                radius -= radius / radiusdec
                rad = radius shr radiusbiasshift
                if (rad <= 1) rad = 0
                for (k in 0 until rad) {
                    radpower[k] = alpha * (((rad * rad - k * k) * radbias) / (rad * rad))
                }
            }
        }
    }

    fun map(b: Int, g: Int, r: Int): Int {
        var bestd = 1000
        var best = -1
        var i = netindex[g]
        var j = i - 1
        while (i < netsize || j >= 0) {
            if (i < netsize) {
                val p = network[i]
                var dist = p[1] - g
                if (dist >= bestd) {
                    i = netsize
                } else {
                    i++
                    if (dist < 0) dist = -dist
                    dist += abs(p[0] - b)
                    if (dist < bestd) {
                        dist += abs(p[2] - r)
                        if (dist < bestd) {
                            bestd = dist
                            best = p[3]
                        }
                    }
                }
            }
            if (j >= 0) {
                val p = network[j]
                var dist = g - p[1]
                if (dist >= bestd) {
                    j = -1
                } else {
                    j--
                    if (dist < 0) dist = -dist
                    dist += abs(p[0] - b)
                    if (dist < bestd) {
                        dist += abs(p[2] - r)
                        if (dist < bestd) {
                            bestd = dist
                            best = p[3]
                        }
                    }
                }
            }
        }
        return best.coerceAtLeast(0)
    }

    private fun unbiasnet() {
        for (i in 0 until netsize) {
            network[i][0] = network[i][0] shr netbiasshift
            network[i][1] = network[i][1] shr netbiasshift
            network[i][2] = network[i][2] shr netbiasshift
            network[i][3] = i
        }
    }

    private fun alterneigh(rad: Int, i: Int, b: Int, g: Int, r: Int) {
        val lo = (i - rad).coerceAtLeast(-1)
        val hi = (i + rad).coerceAtMost(netsize)
        var j = i + 1
        var k = i - 1
        var m = 1
        while (j < hi || k > lo) {
            val a = radpower[m++]
            if (j < hi) {
                val p = network[j++]
                p[0] -= (a * (p[0] - b)) / alpharadbias
                p[1] -= (a * (p[1] - g)) / alpharadbias
                p[2] -= (a * (p[2] - r)) / alpharadbias
            }
            if (k > lo) {
                val p = network[k--]
                p[0] -= (a * (p[0] - b)) / alpharadbias
                p[1] -= (a * (p[1] - g)) / alpharadbias
                p[2] -= (a * (p[2] - r)) / alpharadbias
            }
        }
    }

    private fun altersingle(alpha: Int, i: Int, b: Int, g: Int, r: Int) {
        val n = network[i]
        n[0] -= (alpha * (n[0] - b)) / initalpha
        n[1] -= (alpha * (n[1] - g)) / initalpha
        n[2] -= (alpha * (n[2] - r)) / initalpha
    }

    private fun contest(b: Int, g: Int, r: Int): Int {
        var bestd = Int.MAX_VALUE
        var bestbiasd = bestd
        var bestpos = -1
        var bestbiaspos = bestpos
        for (i in 0 until netsize) {
            val n = network[i]
            val dist = abs(n[0] - b) + abs(n[1] - g) + abs(n[2] - r)
            if (dist < bestd) {
                bestd = dist
                bestpos = i
            }
            val biasdist = dist - (bias[i] shr (intbiasshift - netbiasshift))
            if (biasdist < bestbiasd) {
                bestbiasd = biasdist
                bestbiaspos = i
            }
            val betafreq = freq[i] shr betashift
            freq[i] -= betafreq
            bias[i] += betafreq shl gammashift
        }
        freq[bestpos] += beta
        bias[bestpos] -= betagamma
        return bestbiaspos
    }
}

private class LzwEncoder(
    private val imgW: Int,
    private val imgH: Int,
    private val pixAry: ByteArray,
    colorDepth: Int,
) {
    private val eof = -1
    private val initCodeSize = colorDepth.coerceAtLeast(2)
    private val bits = 12
    private val hsize = 5003
    private var nBits = 0
    private var maxbits = bits
    private var maxcode = 0
    private var maxmaxcode = 1 shl bits
    private val htab = IntArray(hsize)
    private val codetab = IntArray(hsize)
    private var freeEnt = 0
    private var clearFlg = false
    private var gInitBits = 0
    private var clearCode = 0
    private var eofCode = 0
    private var curAccum = 0
    private var curBits = 0
    private val masks = intArrayOf(
        0x0000, 0x0001, 0x0003, 0x0007, 0x000F, 0x001F, 0x003F, 0x007F, 0x00FF,
        0x01FF, 0x03FF, 0x07FF, 0x0FFF, 0x1FFF, 0x3FFF, 0x7FFF, 0xFFFF,
    )
    private var aCount = 0
    private val accum = ByteArray(256)
    private var remaining = 0
    private var curPixel = 0

    fun encode(os: OutputStream) {
        os.write(initCodeSize)
        remaining = imgW * imgH
        curPixel = 0
        compress(initCodeSize + 1, os)
        os.write(0)
    }

    private fun charOut(c: Byte, outs: OutputStream) {
        accum[aCount++] = c
        if (aCount >= 254) flushChar(outs)
    }

    private fun flushChar(outs: OutputStream) {
        if (aCount > 0) {
            outs.write(aCount)
            outs.write(accum, 0, aCount)
            aCount = 0
        }
    }

    private fun clBlock(outs: OutputStream) {
        clHash()
        freeEnt = clearCode + 2
        clearFlg = true
        outputCode(clearCode, outs)
    }

    private fun clHash() {
        for (i in 0 until hsize) htab[i] = -1
    }

    private fun compress(initBits: Int, outs: OutputStream) {
        gInitBits = initBits
        clearFlg = false
        nBits = gInitBits
        maxcode = (1 shl nBits) - 1
        clearCode = 1 shl (initBits - 1)
        eofCode = clearCode + 1
        freeEnt = clearCode + 2
        aCount = 0

        var ent = nextPixel()
        var hshift = 0
        var fcode = hsize
        while (fcode < 65536) {
            hshift++
            fcode *= 2
        }
        hshift = 8 - hshift
        clHash()
        outputCode(clearCode, outs)

        outer@ while (true) {
            val c = nextPixel()
            if (c == eof) break
            fcode = (c shl maxbits) + ent
            var i = (c shl hshift) xor ent
            if (htab[i] == fcode) {
                ent = codetab[i]
                continue
            } else if (htab[i] >= 0) {
                var disp = hsize - i
                if (i == 0) disp = 1
                do {
                    i -= disp
                    if (i < 0) i += hsize
                    if (htab[i] == fcode) {
                        ent = codetab[i]
                        continue@outer
                    }
                } while (htab[i] >= 0)
            }
            outputCode(ent, outs)
            ent = c
            if (freeEnt < maxmaxcode) {
                codetab[i] = freeEnt++
                htab[i] = fcode
            } else {
                clBlock(outs)
            }
        }
        outputCode(ent, outs)
        outputCode(eofCode, outs)
    }

    private fun nextPixel(): Int {
        if (remaining == 0) return eof
        remaining--
        return pixAry[curPixel++].toInt() and 0xFF
    }

    private fun outputCode(code: Int, outs: OutputStream) {
        curAccum = curAccum and masks[curBits]
        if (curBits > 0) curAccum = curAccum or (code shl curBits) else curAccum = code
        curBits += nBits
        while (curBits >= 8) {
            charOut((curAccum and 0xFF).toByte(), outs)
            curAccum = curAccum shr 8
            curBits -= 8
        }
        if (freeEnt > maxcode || clearFlg) {
            if (clearFlg) {
                nBits = gInitBits
                maxcode = (1 shl nBits) - 1
                clearFlg = false
            } else {
                nBits++
                maxcode = if (nBits == maxbits) maxmaxcode else (1 shl nBits) - 1
            }
        }
        if (code == eofCode) {
            while (curBits > 0) {
                charOut((curAccum and 0xFF).toByte(), outs)
                curAccum = curAccum shr 8
                curBits -= 8
            }
            flushChar(outs)
        }
    }
}
