package jp.swingchat

import android.app.Dialog
import android.content.Context
import android.graphics.*
import android.hardware.*
import android.view.*
import android.widget.*
import kotlin.math.*

internal class MotionDialog(ctx: MainActivity) : Dialog(ctx), SensorEventListener {
    private val manager = ctx.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val sensor = manager.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)
    private val graph = TraceView(ctx)
    private val rows = mutableListOf<MotionRow>()
    private val save = Button(ctx)
    private val status = TextView(ctx)
    private val finishRecording = Runnable { freeze() }
    private val toggle = Button(ctx)
    private var recording = false
    private val timeout = Runnable {
        if (graph.samples.isEmpty()) {
            freeze()
            toggle.text = "データなし · 再試行"
        }
    }

    init {
        requestWindowFeature(Window.FEATURE_NO_TITLE)
        val box = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24,24,24,24)
            setBackgroundColor(Color.rgb(14,20,17))
        }
        box.addView(TextView(ctx).apply {
            text = "加速度の波形　直近8秒\n前後1秒は静止し、5往復ほど振ります。\n● は強い山の候補です。中央でも出ることがあります。"
            setTextColor(Color.WHITE)
        })
        box.addView(graph, LinearLayout.LayoutParams(-1,0,1f))
        toggle.setOnClickListener { if (recording) freeze() else begin() }
        box.addView(status.apply { setTextColor(Color.LTGRAY) })
        val style = Spinner(ctx).apply {
            adapter = ArrayAdapter(ctx,android.R.layout.simple_spinner_dropdown_item,
                listOf("普通","ゆっくり","速い","小さく","大きく","その他"))
        }
        box.addView(style)
        box.addView(toggle)
        box.addView(save.apply {
            text = "全記録をCSVで保存"
            setOnClickListener {
                val tag = listOf("normal","slow","fast","small","large","other")[style.selectedItemPosition]
                ctx.exportTrace(tag,motionCsv(rows,tag))
            }
        })
        box.addView(Button(ctx).apply { text="閉じる"; setOnClickListener { dismiss() } })
        setContentView(box)
    }

    override fun onStart() {
        super.onStart()
        window?.setLayout(-1, (context.resources.displayMetrics.heightPixels*.85).toInt())
        begin()
    }

    private fun begin() {
        rows.clear()
        save.isEnabled = false
        graph.samples.clear()
        graph.invalidate()
        recording = sensor != null && manager.registerListener(this,sensor,10_000)
        toggle.text = if (recording) "記録を止める" else "加速度センサーが利用できません"
        toggle.isEnabled = recording
        if (recording) {
            val gyro = manager.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
            val hasGyro = gyro != null && manager.registerListener(this,gyro,10_000)
            status.text = if (hasGyro) "記録中　加速度＋ジャイロ（最大60秒）" else "記録中　加速度のみ（最大60秒）"
            graph.postDelayed(finishRecording,60000)
            graph.keepScreenOn = true
            graph.postDelayed(timeout,3000)
        }
    }

    fun freeze() {
        if (!recording) return
        recording = false
        graph.removeCallbacks(finishRecording)
        save.isEnabled = graph.samples.isNotEmpty()
        if (save.isEnabled) {
            val seconds = (rows.last().time-rows.first().time)/1e9
            status.text = "全記録 %.1f 秒　%d 件".format(seconds,rows.size)
        } else status.text = "加速度の記録なし"
        manager.unregisterListener(this)
        graph.removeCallbacks(timeout)
        graph.keepScreenOn = false
        if (toggle.isEnabled) toggle.text = "消去して再計測"
    }

    override fun onStop() { freeze(); super.onStop() }
    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    override fun onSensorChanged(event: SensorEvent) {
        if (!recording) return
        val (x,y,z) = event.values
        val gyro = event.sensor.type == Sensor.TYPE_GYROSCOPE
        rows.add(MotionRow(event.timestamp,gyro,x,y,z))
        if (gyro) return
        graph.samples.addLast(Reading(event.timestamp,x,y,z))
        while (event.timestamp - graph.samples.first().time > WINDOW_NS) graph.samples.removeFirst()
        graph.postInvalidateOnAnimation()
    }
}

private const val WINDOW_NS = 8_000_000_000L

internal class Reading(val time: Long, val x: Float, val y: Float, val z: Float) {
    val magnitude = sqrt(x*x+y*y+z*z)
}

// Keep the strongest peak in a short cluster. These are not confirmed turns.
internal fun peaks(data: List<Reading>): List<Int> {
    val result = mutableListOf<Int>()
    val threshold = max(1.5f, (data.maxOfOrNull { it.magnitude } ?: 0f)*.35f)
    for (i in 1 until data.lastIndex) {
        val v = data[i].magnitude
        if (v < threshold || v <= data[i-1].magnitude || v < data[i+1].magnitude) continue
        val last = result.lastOrNull()
        if (last == null || data[i].time-data[last].time >= 180_000_000L) result.add(i)
        else if (v > data[last].magnitude) result[result.lastIndex] = i
    }
    return result
}

private class TraceView(ctx: Context): View(ctx) {
    val samples = ArrayDeque<Reading>()
    private val pen = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val unit = resources.displayMetrics.density
    private val colors = intArrayOf(0xffc4f56b.toInt(),0xffff928c.toInt(),0xff71ccff.toInt(),0xffc3a4ff.toInt())
    private val names = arrayOf("合成（重力除去）","X　左右","Y　上下","Z　画面に垂直")

    override fun onDraw(canvas: Canvas) {
        val end = samples.lastOrNull()?.time ?: return
        val scale = ceil(max(2f,samples.maxOf { it.magnitude }))
        val row = (height-24*unit)/4f
        fun pos(s: Reading) = width*(1f-(end-s.time).toFloat()/WINDOW_NS)
        pen.textSize = 12*unit
        pen.strokeWidth = unit
        pen.color = 0xff38413c.toInt()
        for (i in 0..8) canvas.drawLine(width*i/8f,0f,width*i/8f,row*4,pen)
        for (n in 0..3) {
            val zero = row*(n+.6f)
            fun ordinate(s: Reading): Float {
                val value = when(n) { 0 -> s.magnitude; 1 -> s.x; 2 -> s.y; else -> s.z }
                return zero-value/scale*row*.34f
            }
            pen.color = Color.DKGRAY
            canvas.drawLine(0f,zero,width.toFloat(),zero,pen)
            pen.color = colors[n]
            canvas.drawText(names[n],4f,row*n+pen.textSize,pen)
            path.reset()
            for ((i,s) in samples.withIndex()) {
                if (i==0) path.moveTo(pos(s),ordinate(s)) else path.lineTo(pos(s),ordinate(s))
            }
            pen.style = Paint.Style.STROKE
            canvas.drawPath(path,pen)
            pen.style = Paint.Style.FILL
            if (n==0) {
                pen.color = 0xffff78ac.toInt()
                for (i in peaks(samples)) canvas.drawCircle(pos(samples[i]),ordinate(samples[i]),3*unit,pen)
            }
        }
        pen.color = Color.LTGRAY
        canvas.drawText("−8秒　　1目盛 1秒　　±${scale.toInt()} m/s²　　0秒",0f,height-5*unit,pen)
    }
}
