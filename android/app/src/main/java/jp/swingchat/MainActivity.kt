package jp.swingchat

import android.app.Activity
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.hardware.*
import android.graphics.*
import android.content.Context
import android.view.*
import android.widget.*
import android.text.InputFilter


class MainActivity : Activity() {
    private val pendingCsv by lazy { java.io.File(cacheDir,"pending-swing.csv") }

    fun exportTrace(tag: String, data: String) {
        try {
            pendingCsv.writeText(data)
            val stamp = java.text.SimpleDateFormat("yyyyMMdd-HHmmss", java.util.Locale.ROOT).format(java.util.Date())
            val picker = android.content.Intent(android.content.Intent.ACTION_CREATE_DOCUMENT).apply {
                addCategory(android.content.Intent.CATEGORY_OPENABLE)
                type = "text/csv"
                putExtra(android.content.Intent.EXTRA_TITLE,"Swing-${tag}-${stamp}.csv")
            }
            startActivityForResult(picker,72)
        } catch (e: Exception) {
            Toast.makeText(this,"保存画面を開けませんでした",Toast.LENGTH_LONG).show()
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: android.content.Intent?) {
        super.onActivityResult(requestCode,resultCode,data)
        if (requestCode != 72) return
        val uri = data?.data
        if (resultCode != RESULT_OK || uri == null) {
            pendingCsv.delete()
            return
        }
        val bytes = runCatching { pendingCsv.readBytes() }.getOrNull()
        pendingCsv.delete()
        val resolver = contentResolver
        Thread {
            val message = try {
                checkNotNull(resolver.openOutputStream(uri,"wt")).use { output ->
                    output.write(checkNotNull(bytes))
                }
                "CSVを保存しました"
            } catch (e: Exception) {
                "保存できませんでした。保存先を変更してください"
            }
            runOnUiThread { Toast.makeText(applicationContext,message,Toast.LENGTH_LONG).show() }
        }.start()
    }

    private val lime = Color.rgb(196,245,107)
    private var diagnostic: MotionDialog? = null
    private var lastReport = ""
    private var light: LightView? = null
    private lateinit var message: EditText
    private lateinit var fontChoice: Spinner
    private lateinit var stroke: Spinner
    private lateinit var resolution: Spinner
    private lateinit var palette: Spinner
    private lateinit var advance: SeekBar
    private lateinit var coverage: SeekBar
    private lateinit var brightness: SeekBar
    private lateinit var reverse: CheckBox
    private var savedBrightness = -1f
    private var savedMode = 0
    private var savedRate = 0f
    private val prefs by lazy { getSharedPreferences("settings", MODE_PRIVATE) }
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun label(text: String, size: Float = 14f) = TextView(this).apply { this.text=text; textSize=size; setTextColor(Color.LTGRAY); setPadding(0,dp(10),0,dp(6)) }
    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); settings() }
    private fun settings() {
        val root = LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(dp(24),dp(18),dp(24),dp(24)); setBackgroundColor(Color.rgb(17,22,19)) }
        val scroll=ScrollView(this).apply { addView(root); isFillViewport=true }
        if(Build.VERSION.SDK_INT>=30) scroll.setOnApplyWindowInsetsListener { v,ins -> val s=ins.getInsets(WindowInsets.Type.systemBars());v.setPadding(s.left,s.top,s.right,s.bottom);ins }
        else scroll.fitsSystemWindows=true
        root.addView(label("SWING ↗",36f));root.addView(label("横振りで、空中にことばを。",18f))
        root.addView(label("画面を正面に向け、上端を左右に倒して約3往復。\nそのまま振り続けると選んだ方向で表示します。"))
        root.addView(Button(this).apply {
            text="画面更新と同期テスト"
            setOnClickListener { startActivity(android.content.Intent(this@MainActivity,SyncActivity::class.java)) }
        })
        root.addView(Button(this).apply {
            text="波形を記録・CSV保存"
            setOnClickListener {
                diagnostic=MotionDialog(this@MainActivity).apply { show() }
            }
        })
        root.addView(label("メッセージ（まずは1文字がおすすめ）"))
        message=EditText(this).apply { setText(prefs.getString("text","H"));setTextColor(Color.WHITE);setSingleLine();filters=arrayOf(InputFilter.LengthFilter(4));textSize=30f };root.addView(message)
        fun slider(title: String, min: Int, max: Int, value: Int, unit: String, step: Int = 1): SeekBar {
            val text=label("$title  ${value*step}$unit");root.addView(text)
            return SeekBar(this).apply { this.min=min;this.max=max;progress=value;root.addView(this);setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener{
                override fun onProgressChanged(s:SeekBar?,p:Int,user:Boolean){ text.text="$title  ${p*step}$unit" }
                override fun onStartTrackingTouch(s:SeekBar?){};override fun onStopTrackingTouch(s:SeekBar?){}
            }) }
        }
        coverage=slider("振り幅の中央に表示",30,100,prefs.getInt("coverage",70),"%")
        root.addView(label("1文字は設定幅の42%に集中します。設定70%で中央約29%です。複数文字は設定幅全体を使います。"))
        advance=slider("表示を早める",0,30,prefs.getInt("advanceSteps",15)," ms",5)
        root.addView(label("0 msで前版と同じ。進行方向にずれるときは増やし、手前なら減らします。上限は片道時間の25%です。"))
        brightness=slider("画面の明るさ",20,100,prefs.getInt("brightness",80),"%")
        fun spinner(title:String,items:List<String>,index:Int):Spinner {root.addView(label(title));return Spinner(this).apply { adapter=ArrayAdapter(this@MainActivity,android.R.layout.simple_spinner_dropdown_item,items);setSelection(index);root.addView(this) } }
        stroke=spinner("文字を表示する方向（画面を見たとき）",Stroke.values().map { it.label },prefs.getInt("stroke",0))
        root.addView(label("片側だけ表示する場合も、戻すときは同じリズムで振ってください。"))
        fontChoice=spinner("フォント",listOf("専用ドット（A〜Z・0〜9）","Android標準"),prefs.getInt("fontChoice",0))
        root.addView(label("小文字・日本語・記号を含む場合は全文を標準フォントで表示します。"))
        resolution=spinner("横の解像度（縦32段）",listOf("自動（振る速さと描画頻度）","16列","24列","32列"),prefs.getInt("grid",0))
        if(lastReport.isNotEmpty()) root.addView(label(lastReport))
        root.addView(label("終了後、描画した列数／設定列数を表示します。4文字で24列未満なら少しゆっくり振ってください。"))
        palette=spinner("文字の色",listOf("ライム","ホワイト","ブルー","ピンク"),prefs.getInt("color",0))
        reverse=CheckBox(this).apply { text="文字の進む方向を反転";setTextColor(Color.LTGRAY);isChecked=prefs.getBoolean("reverse",false) };root.addView(reverse)
        root.addView(Button(this).apply {
            text="横振りの学習を開始"
            setOnClickListener { startLight() }
        })
        root.addView(label("画面を正面に向けて左右に振ってください。止まると再学習します。ストラップを使い周囲の空間を確保してください。強い点滅が苦手な方は使用を控えてください。"))
        setContentView(scroll)
    }
    @Suppress("DEPRECATION") private fun currentDisplay() = windowManager.defaultDisplay
    private fun startLight() {
        val text=message.text.toString().trim().ifEmpty { "H" }
        prefs.edit().putInt("fontChoice",fontChoice.selectedItemPosition).putInt("stroke",stroke.selectedItemPosition).putInt("advanceSteps",advance.progress).putString("text",text).putInt("coverage",coverage.progress).putInt("brightness",brightness.progress).putInt("grid",resolution.selectedItemPosition).putInt("color",palette.selectedItemPosition).putBoolean("reverse",reverse.isChecked).apply()
        val colors=intArrayOf(lime,Color.WHITE,Color.rgb(114,202,255),Color.rgb(255,140,186))
        val colCount=intArrayOf(0,16,24,32)[resolution.selectedItemPosition]
        val attrs=window.attributes;savedBrightness=attrs.screenBrightness;savedMode=attrs.preferredDisplayModeId;savedRate=attrs.preferredRefreshRate
        val display=currentDisplay();val current=display.mode
        val best=display.supportedModes.filter { it.physicalWidth==current.physicalWidth&&it.physicalHeight==current.physicalHeight }.maxByOrNull { it.refreshRate }
        attrs.preferredDisplayModeId=best?.modeId?:current.modeId;attrs.preferredRefreshRate=best?.refreshRate?:display.refreshRate;attrs.screenBrightness=brightness.progress/100f;window.attributes=attrs
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val stage=FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }
        light=LightView(this,text,colCount,colors[palette.selectedItemPosition],reverse.isChecked,coverage.progress,advance.progress*5,Stroke.values()[stroke.selectedItemPosition],fontChoice.selectedItemPosition==0)
        stage.addView(light,FrameLayout.LayoutParams(-1,-1))
        val exit=Button(this).apply { this.text="終了 ×";alpha=.16f;setOnClickListener { stopLight() } }
        stage.addView(exit,FrameLayout.LayoutParams(dp(100),dp(54),Gravity.BOTTOM or Gravity.END).apply {setMargins(dp(16),0,dp(16),dp(28))})
        setContentView(stage)
        if(Build.VERSION.SDK_INT>=30){window.insetsController?.apply { hide(WindowInsets.Type.systemBars());systemBarsBehavior=WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE }}
        else window.decorView.systemUiVisibility=View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
    }
    private fun stopLight() {
        if(light==null)return
        lastReport=light?.report.orEmpty()
        light?.halt();light=null
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val attrs=window.attributes;attrs.screenBrightness=savedBrightness;attrs.preferredDisplayModeId=savedMode;attrs.preferredRefreshRate=savedRate;window.attributes=attrs
        if(Build.VERSION.SDK_INT>=30)window.insetsController?.show(WindowInsets.Type.systemBars())
        else window.decorView.systemUiVisibility=View.SYSTEM_UI_FLAG_VISIBLE
        settings()
    }
    override fun onPause(){diagnostic?.freeze();stopLight();super.onPause()}
    @Deprecated("Platform back callback for minSdk 26") override fun onBackPressed(){if(light!=null)stopLight() else super.onBackPressed()}
}

private class LightView(
    context: Context, text: String, private val columns: Int, private val ink: Int,
    private val reverse: Boolean, private val coverage: Int, private val advanceMs: Int, private val stroke: Stroke, useDots: Boolean
): View(context), SensorEventListener {
    private val single = text.codePointCount(0,text.length)==1
    private val motion = HorizontalSweep()
    private val manager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private var sensorError = false
    private var lastSensor = 0L
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
    private val rows = 32
    private val grids = HashMap<Int, Array<IntArray>>()
    private var fps = 0.0
    private var previous = 0L
    private var pass = -1L
    private var count = 12
    private var seen = 0L
    var report = ""
        private set
    private var active=true
    init {
        if (useDots && SwingFont.supports(text)) {
            for (n in 4..64) {
                if (columns==0 || columns==n) grids[n]=SwingFont.render(text,n)
            }
        } else {
            prepareStandard(text)
        }
        count=if(columns==0) 12 else columns
        contentDescription="ジャイロ表示（${stroke.label}）"
    }

    private fun prepareStandard(text: String) {
        // Sample glyph coverage at high resolution before averaging into each stripe.
        val bitmap=Bitmap.createBitmap(384,rows*4,Bitmap.Config.ARGB_8888)
        val canvas=Canvas(bitmap)
        paint.color=Color.WHITE
        paint.typeface=Typeface.create("sans-serif",Typeface.BOLD)
        paint.textSize=120f
        val bounds=Rect()
        paint.getTextBounds(text,0,text.length,bounds)
        val scaleY=(bitmap.height-8f)/bounds.height().coerceAtLeast(1)
        canvas.scale(368f/bounds.width().coerceAtLeast(1), scaleY)
        canvas.drawText(text,-bounds.left+8f* bounds.width()/368f,4f/scaleY-bounds.top,paint)
        val sums=Array(rows){IntArray(bitmap.width+1)}
        for(y in 0 until rows) for(x in 0 until bitmap.width) {
            var alpha=0
            for(k in 0..3) alpha+=Color.alpha(bitmap.getPixel(x,y*4+k))
            sums[y][x+1]=sums[y][x]+alpha
        }
        for(n in 4..64) {
            if(columns!=0 && n!=columns) continue
            grids[n]=Array(n){x->
                val a=x*bitmap.width/n
                val b=(x+1)*bitmap.width/n
                IntArray(rows){y-> (sums[y][b]-sums[y][a])/(4*(b-a)) }
            }
        }
        bitmap.recycle()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        val sensor = manager.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
        sensorError = sensor == null || !manager.registerListener(this,sensor,10_000)
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (!active) return
        motion.sample(event.timestamp,event.values[2])
        lastSensor = event.timestamp
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    fun halt() {
        active = false
        manager.unregisterListener(this)
    }
    override fun onDetachedFromWindow() { halt(); super.onDetachedFromWindow() }

    override fun onDraw(canvas: Canvas) {
        canvas.drawColor(Color.BLACK)
        if (!active) return
        postInvalidateOnAnimation()
        val now = SystemClock.elapsedRealtimeNanos()
        // Measure draw cadence, including skipped updates. Freeze the grid for each pass.
        val hz=display?.refreshRate?.toDouble() ?: 60.0
        val elapsed=now-previous
        previous=now
        if(fps==0.0 || elapsed>150_000_000L) fps=hz
        else if(elapsed>0) fps=minOf(hz, 1e9/(.95*1e9/fps + .05*elapsed))
        if(pass!=motion.passStart) {
            if(seen!=0L) {
                val used=java.lang.Long.bitCount(seen)
                report="直近の表示  ${hz.toInt()} Hz・描画約${Math.round(fps)} fps・横 ${used}/${count} 列・縦32段"
            }
            seen=0L
            pass=motion.passStart
            count=if(columns==0) motion.suggestedColumns(fps,coverage,single) else columns
        }
        val column = motion.column(now,count,coverage,single,advanceMs,stroke)
        if (column >= 0) {
            seen=seen or (1L shl column)
            val index = if (reverse) count-1-column else column
            val stripe=width*.055f;val height=height*.72f;val top=(this.height-height)/2f
            val line=grids.getValue(count)[index]
            paint.color=ink
            for(row in line.indices) if(line[row]>0) {
                paint.alpha=line[row]
                canvas.drawRect((width-stripe)/2f,top+row*height/rows,(width+stripe)/2f,top+(row+1)*height/rows,paint)
            }
        } else if (motion.steps < 6 || now-lastSensor > 150_000_000L) {
            paint.color=Color.WHITE
            paint.textAlign=Paint.Align.CENTER
            paint.textSize=width*.04f
            val hint=when {
                sensorError -> "ジャイロを取得できません"
                lastSensor==0L -> "センサー待機中"
                now-lastSensor>150_000_000L -> "センサー更新停止"
                else -> "左右に振り続けてください　${motion.steps} / 6"
            }
            canvas.drawText(hint,width/2f,height*.5f,paint)
        }
    }
}
