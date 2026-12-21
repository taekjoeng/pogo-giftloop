package kr.local.giftloop;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputFilter;
import android.text.InputType;
import android.view.Gravity;
import android.view.WindowInsets;
import android.widget.*;
import static kr.local.giftloop.Ui.*;

public final class MainActivity extends Activity {
    private Ui u;
    private Setup s;
    private ScrollView scroll;
    private LinearLayout body;
    private int position;
    private boolean displayedReady;
    private final Runnable refresh=new Runnable(){
        @Override public void run(){
            if(displayedReady!=GiftService.connected) {
                position=scroll.getScrollY();render();
            }
            scroll.postDelayed(this,800);
        }
    };
    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        u=new Ui(this);
        getWindow().setDecorFitsSystemWindows(false);
        scroll=new ScrollView(this);
        scroll.setBackgroundColor(PAPER);
        scroll.setOnApplyWindowInsetsListener((v,i)->{
            android.graphics.Insets m=i.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
            v.setPadding(m.left,m.top,m.right,m.bottom);
            return i;
        });
        setContentView(scroll);
    }
    @Override public void onPause() {scroll.removeCallbacks(refresh);position=scroll.getScrollY(); super.onPause();}
    @Override public void onResume() {super.onResume(); render();scroll.postDelayed(refresh,800);}
    private void render() {
        s=new Setup(this);
        boolean ready=GiftService.connected;
        displayedReady=ready;
        scroll.removeAllViews();
        body=u.column(20,0,0);
        scroll.addView(body);
        LinearLayout head=u.row();
        ImageView logo=new ImageView(this);
        logo.setImageResource(R.drawable.gift);
        head.addView(logo,u.dp(40),u.dp(40));
        LinearLayout title=u.column(0,0,0);
        u.line(title,u.text(getString(R.string.app_name),22,INK,true),0);
        u.line(title,u.text(getString(R.string.creator),12,SUB,false),3);
        u.item(head,title,11,1);
        TextView state=u.text(ready?"연결됨":"설정 필요",13,ready?GREEN:SUB,true);
        state.setBackground(u.shape(ready?MINT:0xffe4eae7,24));u.pad(state,12,7);
        head.addView(state);
        u.line(body,head,4);

        LinearLayout hero=u.column(20,PINE,23);
        u.line(hero,u.text("오늘의 선물 교환",14,0xffb1e9d5,true),0);
        u.line(hero,u.text((s.willOpen()?"낮은 우정도부터 "+(s.willSend()?"열고\n":"열어요"):"")
            +(s.willSend()?(s.available?"보낼 수 있는 순으로 보내요":"이름순으로 보내요"):""),22,WHITE,true),9);
        String details=s.willOpen()?(s.allowFull?"가방이 가득 차도 열기":"가방이 가득 차면 열기 중단"):"이미 보낸 친구는 건너뛰기";
        u.line(hero,u.text(details,14,0xffcbecdf,false),10);
        LinearLayout pills=u.row();
        u.item(pills,pill("열기  "+(s.daily?"하루 한도":s.opens+"개")),0,1);
        u.item(pills,pill("보내기  "+(s.allStock?"보유분":s.sends+"개")),9,1);
        u.line(hero,pills,16);
        u.line(body,hero,21);
        u.line(body,u.button(ready?"포켓몬 GO 열기":"접근성 설정 열기",GREEN,WHITE,v->{
            if(ready) launch(); else permissions();
        }),12);
        Switch overlay=toggle("게임 위에 버튼 표시",s.prefs.getBoolean(GiftService.SHOW_OVERLAY,true));
        overlay.setOnCheckedChangeListener((button,checked)->{
            s.prefs.edit().putBoolean(GiftService.SHOW_OVERLAY,checked).apply();
            position=scroll.getScrollY();render();
        });
        u.line(body,overlay,5);
        String tip=!ready?"화면 인식과 터치에 접근성 권한이 필요해요. 게임 자동 조작은 계정 제재로 이어질 수 있어요.":
                !overlay.isChecked()?"버튼을 숨겼어요. 다시 표시하려면 위 스위치를 켜세요. 접근성 권한은 유지돼요.":
                "검색을 비우고 프렌드 목록 맨 위에서 ‘시작’을 누르세요. 실행 중에는 스크롤하지 마세요. 대기 중에는 ×로 버튼을 숨길 수 있어요.";
        u.line(body,u.text(tip,14,SUB,false),0);

        LinearLayout cards=u.column(17,WHITE,20);
        LinearLayout settingsTitle=u.row();
        u.item(settingsTitle,u.text("실행 설정",17,INK,true),0,1);
        if(s.fit.phone)u.item(settingsTitle,u.button("한 번에 보정",MINT,GREEN,v->calibrate()),6,0);
        u.line(cards,settingsTitle,0);
        if(s.fit.phone)u.line(cards,u.text(s.width+" × "+s.height+"  ·  "+s.noticeSummary(),13,SUB,false),6);
        u.line(cards,entry("처리 수량",s.daily&&s.allStock?"자동  〉":s.daily||s.allStock?"일부 자동  〉":"직접 지정  〉",v->limits()),9);
        if(s.pins.containsKey(Flow.Mark.AVAILABLE) && s.pins.containsKey(Flow.Mark.BY_AVAILABLE)) {
            u.line(cards,entry("보내는 순서",s.available?"보낼 수 있음  〉":"이름순  〉",v->{
                new AlertDialog.Builder(this).setTitle("보내는 순서").setItems(
                  new String[]{"선물 보낼 수 있음 우선","이름 오름차순"},(d,n)->{
                    s.prefs.edit().putBoolean("available",n==0).apply();position=scroll.getScrollY();render();
                  }).show();
            }),1);
        }
        Switch full=toggle("가방이 가득 차도 열기",s.allowFull);
        full.setOnCheckedChangeListener((b,checked)->{
            s.prefs.edit().putBoolean("allowFull",checked).apply();position=scroll.getScrollY();render();
        });
        u.line(cards,full,0);
        u.line(cards,u.text(s.allowFull?"가방 안내에서 계속 열기를 선택해요. 일반 도구 대신 별의모래만 받을 수 있어요.":
               "가방 안내가 뜨면 열기를 끝내요. 게임에서도 가방이 가득 차도 열기 설정을 꺼 두세요.",13,SUB,false),0);
        Switch stickers=new Switch(this);
        stickers.setText("포켓몬 스티커 붙이기"); stickers.setTextColor(INK);
        stickers.setTextSize(15);stickers.setMinHeight(u.dp(48));stickers.setChecked(s.stickers);
        stickers.setOnCheckedChangeListener((b,checked)->{
            s.prefs.edit().putBoolean("stickers",checked).apply();position=scroll.getScrollY();render();
        });
        u.line(cards,stickers,8);
        u.line(cards,u.text("포켓몬 탭 첫 두 줄에서 25개, 두 자릿수, 한 자릿수 순으로 골라요. 없으면 선물만 보내요.",13,SUB,false),0);
        Switch quick=new Switch(this);
        quick.setText("선물 연출 빠르게 닫기");quick.setTextColor(INK);
        quick.setTextSize(15);quick.setMinHeight(u.dp(48));quick.setChecked(s.quick);
        quick.setOnCheckedChangeListener((v,checked)->{
            s.prefs.edit().putBoolean("quick",checked).apply();position=scroll.getScrollY();render();
        });
        u.line(cards,quick,8);
        if(s.quick) {
            u.line(cards,u.text("포장이 사라지고 상자가 열리기 시작할 때, 보낼 때는 엽서가 내려가 선물이 드러날 때 × 자리를 한 번 눌러요.",13,SUB,false),0);
            u.line(cards,entry("닫기 타이밍","열기 +"+s.prefs.getInt("delayOpen",0)+"  ·  보내기 +"
                +s.prefs.getInt("delayDrop",0)+" ms  〉",v->timing()),3);
        }
        u.line(cards,entry("버튼 등록",s.progress()+"  〉",v->registration(null)),1);
        u.line(cards,u.text(s.fitLabel(),13,s.fit.automatic()?GREEN:SUB,true),0);
        u.line(cards,entry("접근성 서비스",ready?"켜짐  〉":"꺼짐  〉",v->permissions()),1);
        u.line(body,cards,20);
        if(s.prefs.contains("last")) {
            LinearLayout log=u.column(17,WHITE,20);
            u.line(log,u.text("최근 실행",16,INK,true),0);
            u.line(log,u.text(s.prefs.getString("last",""),14,SUB,false),8);
            String timings=s.prefs.getString("timings","");
            if(!timings.isEmpty())u.line(log,entry("선물별 닫기 기록","보기  〉",v->
                new AlertDialog.Builder(this).setTitle("열기와 보내기 각 최근 10회")
                    .setMessage(timings).setPositiveButton("닫기",null).show()),4);
            u.line(body,log,12);
        }
        u.line(body,u.text("시작하기 전에",16,INK,true),23);
        u.line(body,u.text("이동속도 안내를 감지하면 최대 2분간 기다려요. 안전한 곳에서 안내를 직접 확인하면 게임 화면을 다시 확인하고 이어서 진행해요.",14,SUB,false),8);
        u.line(body,u.text("보낼 때는 목록의 첫 번째 일반 선물을 선택해요. 엽서에 방문 장소가 표시되므로 보관할 엽서는 미리 저장하세요.\n\n‘확인’은 화면 인식만 시험합니다. 실행 중에는 ‘중지’를 누르거나 다른 앱으로 전환하면 멈춰요.",14,SUB,false),8);
        u.line(body,u.button("동작 방식과 데이터 관리",0xffe5eeea,GREEN,v->data()),16);
        u.line(body,u.text("개인용 테스트 버전  ·  게임 계정 로그인 불필요",12,SUB,false),19);
        scroll.post(()->scroll.scrollTo(0,position));
    }
    private TextView pill(String label){
        TextView t=u.text(label,15,GOLD,true);
        t.setGravity(Gravity.CENTER); t.setBackground(u.shape(0xff186252,13));u.pad(t,5,11);return t;
    }
    private Switch toggle(String label,boolean value){
        Switch t=new Switch(this);
        t.setText(label);t.setTextColor(INK);t.setTextSize(15);
        t.setMinHeight(u.dp(48));t.setChecked(value);return t;
    }
    private LinearLayout entry(String title,String value,android.view.View.OnClickListener click) {
        LinearLayout l=u.row(); l.setMinimumHeight(u.dp(49)); l.setOnClickListener(click);l.setFocusable(true);
        u.item(l,u.text(title,15,INK,false),0,1);
        u.item(l,u.text(value,14,GREEN,true),6,0); return l;
    }
    private void permissions(){
        new AlertDialog.Builder(this).setTitle("접근성 서비스 안내")
            .setMessage(getString(R.string.disclosure)+"\n\n안드로이드 설정에서 설치된 앱 → 포고 선물교환을 선택하세요. 사용하지 않을 때는 이곳에서 끌 수 있어요.")
            .setPositiveButton("설정 열기",(d,w)->startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)))
            .setNegativeButton("취소",null).show();
    }
    private void launch(){
        Intent intent=getPackageManager().getLaunchIntentForPackage(Setup.PLAY);
        if(intent==null) intent=getPackageManager().getLaunchIntentForPackage(Setup.GALAXY);
        if(intent!=null) startActivity(intent);
        else Toast.makeText(this,"포켓몬 GO를 직접 열어 주세요.",Toast.LENGTH_LONG).show();
    }
    private void data(){
        new AlertDialog.Builder(this).setTitle("동작 방식과 데이터")
            .setMessage(getString(R.string.disclosure)+"\n\n인터넷 권한은 사용하지 않아요. 실행 중에는 같은 친구가 반복되는지 이름 영역의 모양을 비교하고 종료 시 폐기해요. 전체 스크린샷과 닉네임은 저장하지 않아요.\n\n횟수는 버튼을 누른 뒤 상세 화면으로 돌아온 기준이며 서버에서 확인한 수량과 다를 수 있어요.")
            .setNegativeButton("닫기",null)
            .setNeutralButton("기록 삭제",(d,w)->{s.prefs.edit().remove("last").remove("timings").apply();render();}).show();
    }
    private void calibrate(){
        position=scroll.getScrollY();
        String result=s.calibrate(this);
        render();registration(result);
    }
    private void registration(String result){
        StringBuilder t=new StringBuilder(result==null?s.fitLabel()+"  ·  "+s.noticeSummary():result);
        if(s.fit.phone) {
            t.append("\n안내창이 뜨면 문구와 버튼 위치를 찾아요. 아래 5개는 따로 등록할 필요가 없어요.\n");
            for(Flow.Mark m:Setup.ORDER)if(s.fit.autoNotice(m))t.append("\n").append(s.registrationLabel(m));
        }
        t.append("\n\n").append(s.missing()==null
                ?"필수 버튼이 준비됐어요. 게임에서 ‘확인’으로 인식을 시험해 보세요."
                :"포켓몬 GO에서 ‘등록’을 눌러 빠진 버튼을 지정하세요.").append("\n");
        for(Flow.Mark m:Setup.ORDER)if(!s.fit.autoNotice(m))t.append("\n").append(s.registrationLabel(m));
        AlertDialog.Builder dialog=new AlertDialog.Builder(this).setTitle("버튼 등록   "+s.progress()).setMessage(t.toString());
        if(result==null && s.fit.phone)dialog.setNegativeButton("한 번에 보정",(d,w)->calibrate());
        dialog
          .setPositiveButton("닫기",null).setNeutralButton("등록 초기화",(d,w)->
            new AlertDialog.Builder(this).setTitle("등록한 위치를 모두 지울까요?")
             .setMessage("기본값 복원은 지금 화면 크기에 맞춰 버튼을 다시 불러와요. 모두 지우기를 선택하면 직접 등록해야 해요.").setNegativeButton("취소",null)
             .setPositiveButton("모두 지우기",(a,b)->{s.refs.edit().clear().putInt("width",s.width).putInt("height",s.height).putBoolean("seed1",true).apply();render();})
             .setNeutralButton("기본값 복원",(a,b)->{s.refs.edit().clear().apply();render();}).show()).show();
    }
    private EditText input(LinearLayout root,String label,int value) {
        LinearLayout l=u.row();
        u.item(l,u.text(label,15,INK,true),0,1);
        EditText n=new EditText(this);
        n.setInputType(InputType.TYPE_CLASS_NUMBER);
        n.setFilters(new InputFilter[]{new InputFilter.LengthFilter(3)});
        n.setText(String.valueOf(value)); n.setSelectAllOnFocus(true); n.setEms(3);
        n.setTextColor(GREEN); n.setContentDescription(label);
        n.setGravity(Gravity.CENTER); l.addView(n);
        u.line(root,l,5);return n;
    }
    private SeekBar delay(LinearLayout form,String name,String key) {
        TextView t=u.text("",15,INK,true);u.line(form,t,12);
        SeekBar bar=new SeekBar(this);bar.setMax(10);
        bar.setContentDescription(name);
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar b,int p,boolean fromUser){t.setText(name+"   +"+(p*50)+" ms");}
            public void onStartTrackingTouch(SeekBar b){}
            public void onStopTrackingTouch(SeekBar b){}
        });
        bar.setProgress(s.prefs.getInt(key,0)/50);
        t.setText(name+"   +"+bar.getProgress()*50+" ms");
        bar.setMinimumHeight(u.dp(44));u.line(form,bar,4);return bar;
    }
    private void timing(){
        LinearLayout form=u.column(20,0,0);
        u.line(form,u.text("포장과 엽서가 움직인 뒤 더 기다릴 시간이에요. 너무 늦으면 닫기를 건너뛰어요.",14,SUB,false),0);
        SeekBar open=delay(form,"열기","delayOpen"),send=delay(form,"보내기","delayDrop");
        new AlertDialog.Builder(this).setTitle("닫기 타이밍").setView(form).setNegativeButton("취소",null)
           .setPositiveButton("저장",(d,w)->{
               s.prefs.edit().putInt("delayOpen",open.getProgress()*50).putInt("delayDrop",send.getProgress()*50).apply();
               position=scroll.getScrollY();render();
           }).show();
    }
    private void limits(){
        LinearLayout form=u.column(20,0,0);
        Switch daily=toggle("하루 한도까지 열기",s.daily),all=toggle("가진 선물 모두 보내기",s.allStock);
        u.line(form,daily,0);u.line(form,all,0);
        EditText v=input(form,"단계별 확인할 친구 수",s.visits),a=input(form,"열기 최대",s.opens),
            b=input(form,"보내기 최대",s.sends);
        Runnable update=()->{
            ((android.view.View)v.getParent()).setVisibility(daily.isChecked()&&all.isChecked()?android.view.View.GONE:android.view.View.VISIBLE);
            ((android.view.View)a.getParent()).setVisibility(daily.isChecked()?android.view.View.GONE:android.view.View.VISIBLE);
            ((android.view.View)b.getParent()).setVisibility(all.isChecked()?android.view.View.GONE:android.view.View.VISIBLE);
        };
        daily.setOnCheckedChangeListener((t,on)->update.run());all.setOnCheckedChangeListener((t,on)->update.run());update.run();
        u.line(form,u.text("스위치를 끈 단계만 수량과 친구 수를 제한해요. 0개로 지정하면 그 단계를 건너뛰어요.",14,SUB,false),10);
        ScrollView holder=new ScrollView(this);holder.addView(form);
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("처리 수량").setView(holder)
              .setNegativeButton("취소",null).setPositiveButton("저장",null).create();
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view->{
            try {
                boolean autoOpen=daily.isChecked(),autoSend=all.isChecked();
                int count=autoOpen&&autoSend?s.visits:Integer.parseInt(v.getText().toString()),
                    open=autoOpen?s.opens:Integer.parseInt(a.getText().toString()),
                    send=autoSend?s.sends:Integer.parseInt(b.getText().toString());
                if(count<1 || count>999 || (!autoOpen && !autoSend && open+send<1)
                    || (!autoOpen && open>count) || (!autoSend && send>count)) throw new NumberFormatException();
                s.prefs.edit().putInt("visits",count).putInt("opens",open).putInt("sends",send)
                    .putBoolean("daily",autoOpen).putBoolean("allStock",autoSend).apply();
                position=scroll.getScrollY();dialog.dismiss();render();
            } catch(NumberFormatException e) {
                Toast.makeText(this,"친구 수는 1~999명, 열기와 보내기는 친구 수 이내로 입력해 주세요. 둘 다 0일 수 없어요.",Toast.LENGTH_LONG).show();
            }
        });
    }
}
