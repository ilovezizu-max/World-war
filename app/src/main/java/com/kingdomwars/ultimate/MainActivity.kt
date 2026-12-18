package com.kingdomwars.ultimate

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.view.Gravity
import android.widget.*
import android.app.AlertDialog
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.PrintWriter
import java.net.ServerSocket
import java.net.Socket
import kotlin.concurrent.thread

class MainActivity : Activity() {
    private lateinit var status: TextView
    private lateinit var board: LinearLayout
    private lateinit var info: TextView
    private val cells = IntArray(36)
    private var turn = 1
    private var selected = -1
    private val hp = intArrayOf(100,100)
    private var socket: Socket? = null
    private var writer: PrintWriter? = null
    private var server: ServerSocket? = null
    private var networkGame = false
    private var mySide = 1

    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); showMenu() }
    private fun base(title: String): LinearLayout {
        val root = LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(18,12,18,12); setBackgroundColor(Color.rgb(17,23,34)) }
        root.addView(TextView(this).apply { text=title; textSize=25f; setTextColor(Color.rgb(240,196,80)); gravity=Gravity.CENTER; setPadding(4,8,4,12) })
        return root
    }
    private fun button(label:String, action:()->Unit)=Button(this).apply { text=label; setOnClickListener { action() } }
    private fun showMenu() {
        val root=base("KINGDOM WARS • ULTIMATE")
        root.addView(TextView(this).apply { text="فرماندهی یک قلمرو را بر عهده بگیر. نیرو بساز، سرزمین فتح کن و پایتخت دشمن را تصرف کن."; textSize=17f; setTextColor(Color.WHITE); gravity=Gravity.CENTER; setPadding(12,12,12,20) })
        root.addView(button("شروع نبرد محلی دو نفره") { startGame(false) })
        root.addView(button("میزبان بازی Wi-Fi") { hostGame() })
        root.addView(button("پیوستن با IP میزبان") { joinDialog() })
        root.addView(button("قوانین و راهنما") { rulesDialog() })
        setContentView(root)
    }
    private fun startGame(network:Boolean) {
        cells.fill(0); for(i in 0..5){cells[i]=1;cells[30+i]=2}; cells[2]=3;cells[33]=4
        turn=1;selected=-1;hp[0]=100;hp[1]=100;networkGame=network
        val root=base("KINGDOM WARS")
        status=TextView(this).apply { textSize=17f;setTextColor(Color.WHITE);gravity=Gravity.CENTER;setPadding(4,4,4,8) };root.addView(status)
        info=TextView(this).apply { textSize=14f;setTextColor(Color.LTGRAY);gravity=Gravity.CENTER;setPadding(4,4,4,8) };root.addView(info)
        board=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL;gravity=Gravity.CENTER };root.addView(board,LinearLayout.LayoutParams(-1,0,1f))
        val actions=LinearLayout(this).apply { gravity=Gravity.CENTER };actions.addView(button("آموزش"){rulesDialog()});actions.addView(button("بازگشت"){disconnect();showMenu()});root.addView(actions)
        setContentView(root);render()
    }
    private fun render() {
        status.text="نوبت بازیکن $turn   |   سلامت پادشاهان: ${hp[0]} / ${hp[1]}"
        info.text=if(selected>=0) "خانه انتخاب‌شده: ${selected/6+1}, ${selected%6+1} — خانه مقصد را لمس کن" else "یک مهره خودت را انتخاب کن؛ سپس خانه مجاور را لمس کن."
        board.removeAllViews()
        for(r in 0 until 6){ val row=LinearLayout(this).apply{gravity=Gravity.CENTER}
            for(c in 0 until 6){val i=r*6+c;val color=when(cells[i]){1->Color.rgb(57,126,205);2->Color.rgb(202,72,65);3->Color.rgb(90,180,235);4->Color.rgb(245,125,85);else->if((r+c)%2==0)Color.rgb(52,64,78)else Color.rgb(37,47,60)}
                val label=when(cells[i]){1,2->"♟";3,4->"♛";else->"·"}
                val v=TextView(this).apply{text=label;textSize=25f;gravity=Gravity.CENTER;setTextColor(Color.WHITE);setBackgroundColor(if(i==selected)Color.rgb(220,175,50)else color);setOnClickListener{tap(i)}}
                row.addView(v,LinearLayout.LayoutParams(0,54,1f).apply{setMargins(2,2,2,2)})
            };board.addView(row)
        }
    }
    private fun tap(i:Int) {
        if(networkGame && turn!=mySide){toast("منتظر حرکت حریف بمان");return}
        if(selected<0){if(cells[i]==turn || cells[i]==if(turn==1)3 else 4)selected=i else toast("ابتدا مهره خودت را انتخاب کن")}
        else if(i==selected)selected=-1
        else if(kotlin.math.abs(i/6-selected/6)+kotlin.math.abs(i%6-selected%6)==1){
            val from=selected;val moving=cells[from];val target=cells[i]
            if(target==0 || (turn==1 && target in 2..4) || (turn==2 && target in 1..3)){
                if(target==3||target==4){val victim=if(target==3)0 else 1;hp[victim]=(hp[victim]-25).coerceAtLeast(0)}
                cells[i]=moving;cells[from]=0;if(networkGame)sendMove(from,i);selected=-1
                if(hp[0]==0||hp[1]==0){render();toast("بازیکن ${if(hp[0]==0)2 else 1} پیروز شد!");return}
                turn=3-turn
            }else{selected=i;toast("حرکت نامعتبر")}
        }else{selected=i;toast("فقط یک خانه به بالا، پایین، چپ یا راست")}
        render()
    }
    private fun sendMove(from:Int,to:Int){thread{try{writer?.println("$from,$to");writer?.flush()}catch(_:Exception){}}}
    private fun applyRemote(line:String){runOnUiThread{val p=line.split(",");if(p.size==2)try{val from=p[0].toInt();val to=p[1].toInt();if(from in 0..35&&to in 0..35){val target=cells[to];if(target==3||target==4){val victim=if(target==3)0 else 1;hp[victim]=(hp[victim]-25).coerceAtLeast(0)};cells[to]=cells[from];cells[from]=0;turn=3-turn;selected=-1;render()}}catch(_:Exception){}}}
    private fun hostGame(){startGame(true);mySide=1;status.text="در حال راه‌اندازی میزبان Wi-Fi..."
        thread{try{server=ServerSocket(47821);runOnUiThread{status.text="میزبان آماده است؛ IP گوشی را به بازیکن دوم بده (پورت 47821)"};val s=server!!.accept();socket=s;writer=PrintWriter(s.getOutputStream(),true);runOnUiThread{status.text="بازیکن دوم متصل شد • شما آبی هستید"};val reader=BufferedReader(InputStreamReader(s.getInputStream()));while(true){val line=reader.readLine()?:break;applyRemote(line)}}catch(_:Exception){runOnUiThread{toast("اتصال میزبان قطع شد")}}}
    }
    private fun joinDialog(){val input=EditText(this).apply{hint="IP گوشی میزبان";setSingleLine(true)}
        AlertDialog.Builder(this).setTitle("اتصال به میزبان").setView(input).setPositiveButton("اتصال"){_,_->val ip=input.text.toString().trim();if(ip.isNotEmpty())thread{try{val s=Socket(ip,47821);socket=s;writer=PrintWriter(s.getOutputStream(),true);mySide=2;runOnUiThread{startGame(true);mySide=2;status.text="متصل شدی • شما قرمز هستید"};val reader=BufferedReader(InputStreamReader(s.getInputStream()));while(true){val line=reader.readLine()?:break;applyRemote(line)}}catch(e:Exception){runOnUiThread{toast("اتصال ناموفق: "+e.message)}}}}.setNegativeButton("لغو",null).show()
    }
    private fun rulesDialog(){AlertDialog.Builder(this).setTitle("قوانین نبرد").setMessage("• هر بازیکن با ارتش و پادشاه شروع می‌کند.\n• مهره‌ها یک خانه در چهار جهت حرکت می‌کنند.\n• تصرف خانه پادشاه دشمن ۲۵ واحد از سلامت او کم می‌کند.\n• سلامت هر پادشاه ۱۰۰ است.\n• با صفر شدن سلامت پادشاه، طرف مقابل برنده می‌شود.\n• برای Wi-Fi هر دو گوشی باید روی یک شبکه باشند؛ میزبان IP محلی خود را به بازیکن دوم می‌دهد.").setPositiveButton("باشه",null).show()}
    private fun disconnect(){try{socket?.close();server?.close()}catch(_:Exception){};socket=null;server=null;writer=null}
    private fun toast(s:String)=Toast.makeText(this,s,Toast.LENGTH_LONG).show()
    override fun onDestroy(){disconnect();super.onDestroy()}
}
