package com.mato.syai.note.ai

import android.content.Context
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.PathMeasure
import androidx.core.graphics.PathParser
import kotlin.math.ceil
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.roundToInt

// Coordinates are normalized to a 256-point square before insertion on a page.
object LocalSketch {
    fun catalogue(context: Context) = JSONObject(context.assets.open("models/sketches.json")
        .bufferedReader().use { it.readText() })

    private val colors = listOf("black", "white", "red", "green", "blue", "yellow", "cyan",
        "magenta", "gray", "orange", "purple", "pink", "brown").associateWith {
        when (it) {
            "orange" -> Color.rgb(255, 145, 0)
            "purple" -> Color.rgb(128, 0, 128)
            "pink" -> Color.rgb(255, 105, 180)
            "brown" -> Color.rgb(139, 69, 19)
            else -> Color.parseColor(it)
        }
    }
    private val sketchPalette = listOf(0xFF34323A.toInt(), 0xFF386D9A.toInt(),
        0xFFB65C42.toInt(), 0xFF50765A.toInt())

    fun subjects(catalogue: JSONObject, text: String): List<String> =
        catalogue.keys().asSequence().mapNotNull { name ->
            Regex("""\b${Regex.escape(name)}s?\b""", RegexOption.IGNORE_CASE)
                .find(text)?.let { it.range.first to name }
        }.sortedBy { it.first }.take(4).map { it.second }.toList()

    fun draw(catalogue: JSONObject, names: List<String>, prompt: String): JSONArray {
        require(names.isNotEmpty()) { "Try a subject from the sketch list." }
        val result = JSONArray()
        val colorWords = Regex("""#[a-fA-F0-9]{6}\b|\b(${colors.keys.joinToString("|")})\b""", RegexOption.IGNORE_CASE)
        names.forEachIndexed { index, name ->
            val position = prompt.indexOf(name, ignoreCase = true)
            val colorName = colorWords.findAll(prompt.take(if (position >= 0) position else prompt.length))
                .lastOrNull()?.value ?: colorWords.find(prompt)?.value
            val color = colors[colorName?.lowercase()] ?: colorName?.takeIf { it.startsWith('#') }
                ?.let(Color::parseColor) ?: sketchPalette[index]
            val examples = catalogue.getJSONArray(name)
            val sketch = examples.getJSONArray(Math.floorMod(prompt.hashCode(), examples.length()))
            val size = 256.0 / names.size
            for (i in 0 until sketch.length()) {
                val stroke = sketch.getJSONArray(i)
                val xs = stroke.getJSONArray(0)
                val ys = stroke.getJSONArray(1)
                val points = JSONArray()
                for (j in 0 until xs.length()) {
                    points.put(size * index + xs.getDouble(j) * size / 256)
                    points.put((256 - size) / 2 + ys.getDouble(j) * size / 256)
                }
                val vertices = (0 until points.length() step 2).map { j ->
                    points.getDouble(j) to points.getDouble(j + 1)
                }
                val fitted = fitGeometry(vertices)
                if (fitted != null) {
                    result.put(line(color, 2.5, fitted))
                    continue
                }
                val smoothed = JSONArray()
                vertices.firstOrNull()?.let { smoothed.put(it.first).put(it.second) }
                vertices.zipWithNext().forEach { (a, b) ->
                    smoothed.put(a.first * 0.8 + b.first * 0.2).put(a.second * 0.8 + b.second * 0.2)
                    smoothed.put(a.first * 0.2 + b.first * 0.8).put(a.second * 0.2 + b.second * 0.8)
                }
                vertices.lastOrNull()?.let { smoothed.put(it.first).put(it.second) }
                if (smoothed.length() >= 4) result.put(line(color, 2.5, smoothed))
            }
        }
        return result
    }

    private fun fitGeometry(points: List<Pair<Double, Double>>): JSONArray? {
        val (x, y) = points.firstOrNull() ?: return null
        val (endX, endY) = points.last()
        val dx = endX - x
        val dy = endY - y
        val span = kotlin.math.hypot(dx, dy)
        if (span >= 6 && points.all { (px, py) ->
                val projection = ((px - x) * dx + (py - y) * dy) / (span * span)
                projection in -0.05..1.05 &&
                    kotlin.math.abs((px - x) * dy - (py - y) * dx) / span <= span * 0.045
            }) return JSONArray(listOf(x, y, endX, endY))

        if (points.size < 8) return null
        val left = points.minOf { it.first }
        val right = points.maxOf { it.first }
        val top = points.minOf { it.second }
        val bottom = points.maxOf { it.second }
        val radius = (right - left + bottom - top) / 4
        if (radius < 5 || span > radius * 0.55 ||
            kotlin.math.abs(right - left - (bottom - top)) > radius * 0.4) return null
        val cx = (left + right) / 2
        val cy = (top + bottom) / 2
        if (points.any { (px, py) ->
                kotlin.math.abs(kotlin.math.hypot(px - cx, py - cy) - radius) > radius * 0.23
            }) return null
        return circle(cx, cy, radius)
    }

    private fun circle(cx: Double, cy: Double, radius: Double): JSONArray {
        val points = JSONArray()
        for (index in 0..96) {
            val angle = 2 * Math.PI * index / 96
            points.put(cx + radius * kotlin.math.cos(angle))
            points.put(cy + radius * kotlin.math.sin(angle))
        }
        return points
    }

    fun scene(spec: JSONObject): JSONArray {
        val input = spec.getJSONArray("strokes")
        val output = JSONArray()
        for (index in 0 until minOf(input.length(), 64)) {
            val stroke = input.optJSONObject(index) ?: continue
            val data = stroke.optString("path")
            val color = runCatching { Color.parseColor(stroke.optString("color")) }.getOrNull() ?: continue
            val width = stroke.optDouble("width", 2.0).takeIf { it.isFinite() }?.coerceIn(0.5, 12.0) ?: 2.0
            val radius = stroke.optDouble("r")
            val cx = stroke.optDouble("cx")
            val cy = stroke.optDouble("cy")
            if (stroke.optString("shape") == "circle" && radius in 1.0..128.0 &&
                cx in radius..(256 - radius) && cy in radius..(256 - radius)) {
                output.put(line(color, width, circle(cx, cy, radius)))
                continue
            }
            if (data.isBlank() || data.length > 2400) continue
            val path = runCatching { PathParser.createPathFromPathData(data) }.getOrNull() ?: continue
            val measure = PathMeasure(path, false)
            val position = FloatArray(2)
            var contours = 0
            do {
                val length = measure.length
                if (!length.isFinite() || length <= 0f) continue
                val segments = ceil(length / 1.5).toInt().coerceIn(2, 512)
                val points = JSONArray()
                for (sample in 0..segments) {
                    if (measure.getPosTan(length * sample / segments, position, null) && position.all { it.isFinite() }) {
                        points.put(position[0].coerceIn(0f, 256f).toDouble())
                        points.put(position[1].coerceIn(0f, 256f).toDouble())
                    }
                }
                if (points.length() >= 4) output.put(line(color, width, points))
            } while (++contours < 16 && measure.nextContour())
        }
        require(output.length() > 0) { "The drawing model returned no usable strokes." }
        return output
    }

    fun trace(context: Context, uri: Uri): JSONArray {
        val bitmap = ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
            val factor = minOf(1.0, 320.0 / maxOf(info.size.width, info.size.height))
            decoder.setTargetSize((info.size.width * factor).roundToInt().coerceAtLeast(1),
                (info.size.height * factor).roundToInt().coerceAtLeast(1))
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.setTargetColorSpace(android.graphics.ColorSpace.get(android.graphics.ColorSpace.Named.SRGB))
        }
        try {
            val width = bitmap.width
            val height = bitmap.height
            val pixels = IntArray(width * height)
            bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
            fun ink(x: Int, y: Int): Int {
                if (x !in 0 until width || y !in 0 until height) return 0
                val pixel = pixels[y * width + x]
                if (Color.alpha(pixel) < 96 || minOf(Color.red(pixel), Color.green(pixel), Color.blue(pixel)) > 235) return 0
                fun bin(channel: Int) = (channel / 64) * 85
                return Color.rgb(bin(Color.red(pixel)), bin(Color.green(pixel)), bin(Color.blue(pixel)))
            }
            val stride = width + 1
            val edges = mutableMapOf<Int, MutableMap<Int, MutableList<Int>>>()
            fun edge(color: Int, from: Int, to: Int) {
                edges.getOrPut(color) { linkedMapOf() }.getOrPut(from) { mutableListOf() }.add(to)
            }
            for (y in 0 until height) for (x in 0 until width) {
                val color = ink(x, y)
                if (color == 0) continue
                val top = y * stride + x
                val bottom = top + stride
                if (ink(x, y - 1) != color) edge(color, top, top + 1)
                if (ink(x + 1, y) != color) edge(color, top + 1, bottom + 1)
                if (ink(x, y + 1) != color) edge(color, bottom + 1, bottom)
                if (ink(x - 1, y) != color) edge(color, bottom, top)
            }
            val scale = 256.0 / maxOf(width, height)
            val lines = JSONArray()
            for ((color, graph) in edges) {
                while (graph.isNotEmpty()) {
                    val start = graph.keys.first()
                    val vertices = mutableListOf(start)
                    var current = start
                    do {
                        val next = graph[current] ?: break
                        val endpoint = next.removeAt(next.lastIndex)
                        if (next.isEmpty()) graph.remove(current)
                        vertices.add(endpoint)
                        current = endpoint
                    } while (current != start)
                    if (vertices.size < 5) continue
                    val points = JSONArray()
                    for (i in 0 until vertices.lastIndex) {
                        val first = vertices[i]
                        val second = vertices[i + 1]
                        points.put((first % stride + second % stride) * scale / 2)
                        points.put((first / stride + second / stride) * scale / 2)
                    }
                    points.put(points.getDouble(0)).put(points.getDouble(1))
                    lines.put(line(color, 0.85, points))
                }
            }
            require(lines.length() > 0) { "No visible outlines found in this drawing." }
            return lines
        } finally {
            bitmap.recycle()
        }
    }

    private fun line(color: Int, width: Double, points: JSONArray) =
        JSONObject().put("color", color).put("width", width).put("points", points)
}
