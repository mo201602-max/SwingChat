package jp.swingchat

import android.app.Activity
import android.content.Context
import android.graphics.*
import android.os.Build
import android.os.Bundle
import android.view.*
import android.widget.*
import java.util.Locale

class SyncActivity : Activity() {
    private lateinit var panel: CounterPanel
    private fun dp(n: Int)=(resources.displayMetrics.density*n).toInt()
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val screen=if(Build.VERSION.SDK_INT>=30) requireNotNull(display) else windowManager.defaultDisplay
        val current=screen.mode
        val best=screen.supportedModes.filter {
            it.physicalWidth==current.physicalWidth && it.physicalHeight==current.physicalHeight
        }.maxByOrNull { it.refreshRate } ?: current
        window.attributes=window.attributes.apply {
            preferredDisplayModeId=best.modeId
            preferredRefreshRate=best.refreshRate
        }
        val root=LinearLayout(this).apply {
            orientation=LinearLayout.VERTICAL
            setPadding(dp(20),dp(12),dp(20),dp(12))
            setBackgroundColor(Color.rgb(17,22,19))
        }
        val scroll=ScrollView(this).apply { addView(root); isFillViewport=true }
        if(Build.VERSION.SDK_INT>=30) scroll.setOnApplyWindowInsetsListener { v,ins ->
            val s=ins.getInsets(WindowInsets.Type.systemBars())
            v.setPadding(s.left,s.top,s.right,s.bottom)
            ins
        } else scroll.fitsSystemWindows=true
        fun label(value:String,size:Float=15f)=TextView(this).apply {
            text=value
            textSize=size
            setTextColor(Color.LTGRAY)
            setPadding(0,dp(6),0,dp(6))
            root.addView(this)
        }
        label("画面更新と同期テスト",23f)
        label("数字が高速で変化します。点滅が苦手な方は使用を控えてください。",13f)
        val target=label("",19f)
        val slider=SeekBar(this).apply {
            min=10
            max=2400
            progress=600
            contentDescription="出力速度（0.1回毎秒単位）"
        }
        root.addView(slider)
        val adjust=LinearLayout(this)
        root.addView(adjust)
        fun button(row:LinearLayout,title:String,action:()->Unit)=Button(this).apply {
            text=title
            textSize=14f
            setOnClickListener { action() }
            row.addView(this,LinearLayout.LayoutParams(0,-2,1f))
        }
        button(adjust,"−0.1"){ slider.progress-- }
        button(adjust,"画面Hzに合わせる"){ slider.progress=Math.round(screen.refreshRate*10) }.apply {
            layoutParams=LinearLayout.LayoutParams(0,-2,2f)
        }
        button(adjust,"＋0.1"){ slider.progress++ }
        panel=CounterPanel(this)
        root.addView(panel,LinearLayout.LayoutParams(-1,dp(130)))
        val stats=label("開始を押してください")
        panel.report={ stats.text=it }
        fun configure() {
            val rate=slider.progress/10.0
            target.text=String.format(Locale.JAPAN,"出力設定  %.1f 回/秒",rate)
            panel.reset(rate)
            stats.text=if(panel.running) "計測中…" else "開始を押してください"
        }
        slider.setOnSeekBarChangeListener(object: SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s:SeekBar?,p:Int,user:Boolean)=configure()
            override fun onStartTrackingTouch(s:SeekBar?) {}
            override fun onStopTrackingTouch(s:SeekBar?) {}
        })
        configure()
        val controls=LinearLayout(this)
        root.addView(controls)
        button(controls,"開始・再計測"){ panel.runTest(); configure() }
        button(controls,"停止"){ panel.stopTest() }
        button(controls,"戻る"){ finish() }
        label("左は設定速度で進む数字、右は予定回数と描画回数の差の下1桁です。右が0で止まり、重複も飛びも0なら、描画ごとに1回更新できています。")
        label("速度を変えると集計をリセットします。画面HzはAndroidの報告値、描画はアプリ側の計測です。パネルの実際の発光は測れません。",13f)
        setContentView(scroll)
    }

    override fun onPause() {
        panel.stopTest()
        super.onPause()
    }
}

private class CounterPanel(context: Context): View(context), Choreographer.FrameCallback {
    private val scheduler=Choreographer.getInstance()
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface=Typeface.MONOSPACE
        textAlign=Paint.Align.CENTER
    }
    private val digits=Array(10){ it.toString() }
    private var probe=FrameProbe(60.0)
    private var stamp=-1L
    private var reported=0.0
    var report:(String)->Unit={}
    var running=false
        private set

    fun reset(rate:Double) {
        probe=FrameProbe(rate)
        stamp=-1L
        reported=0.0
        invalidate()
    }
    fun runTest() {
        if (!running) scheduler.postFrameCallback(this)
        running=true
    }
    fun stopTest() {
        running=false
        scheduler.removeFrameCallback(this)
        if(probe.seconds>0) publish()
    }
    override fun doFrame(frameTimeNanos: Long) {
        if(!running) return
        stamp=frameTimeNanos
        invalidate()
        scheduler.postFrameCallback(this)
    }
    private fun publish() {
        val t=probe.seconds
        reported=t
        report(String.format(Locale.JAPAN,
            "画面 %.2f Hz　描画 %.2f fps\n数字の更新 %.2f 回/秒　計測 %.1f 秒\n重複 %d　飛び %d　差 %+d",
            display?.refreshRate ?: 0f,probe.draws/t,(probe.draws-probe.repeats)/t,t,
            probe.repeats,probe.skipped,probe.drift))
    }
    override fun onDraw(canvas:Canvas) {
        if(running && stamp>=0) {
            probe.draw(stamp)
            if(probe.seconds-reported>=.5) {
                reported=probe.seconds
                post { if(running && probe.seconds>0) publish() }
            }
        }
        canvas.drawColor(Color.BLACK)
        paint.color=Color.LTGRAY
        paint.textSize=height*.12f
        canvas.drawText("出力",width*.25f,height*.18f,paint)
        canvas.drawText("同期のずれ",width*.75f,height*.18f,paint)
        paint.textSize=height*.8f
        canvas.drawText(digits[probe.digit],width*.25f,height*.88f,paint)
        paint.color=Color.rgb(196,245,107)
        canvas.drawText(digits[probe.phase],width*.75f,height*.88f,paint)
    }
}
