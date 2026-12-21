package kr.local.giftloop;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.app.KeyguardManager;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.*;
import android.hardware.HardwareBuffer;
import android.os.*;
import android.view.*;
import android.view.accessibility.*;
import android.widget.*;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import kr.local.giftloop.Flow.Mark;
import kr.local.giftloop.ScreenFit.Pin;
import kr.local.giftloop.ScreenFit.Hits;
import kr.local.giftloop.Flow.Action;
import static kr.local.giftloop.Ui.*;

/** Foreground-only, manually started sessions. No login, network, or background game control. */
public final class GiftService extends AccessibilityService {
    static final String SHOW_OVERLAY="showOverlay";
    static volatile boolean connected;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private WindowManager wm;
    private SharedPreferences settings;
    private Ui u;
    private View overlay;
    private TextView status;
    private WindowManager.LayoutParams params;
    private Bitmap preview;
    private Setup setup;
    private Flow run;
    private String attachedPackage;
    private boolean showing, full;
    private int generation, dragX, dragY;
    private long waitSince, started, lastShot;
    private long speedSince=-1;
    private static final long SPEED_WAIT=120000;
    private EnumSet<Mark> previous;
    private Hits positions;
    private long[] lastIdentity;
    private boolean scanning,sendScanFromTop;
    private int lastSentOnlyRows;
    private long lastPage, previousPage;
    private int lastY, lastStock, pages, repeats, attachedCount;
    private int lastBag, lastAckY, lastContinueY;
    private Notice notices;
    private Mark transientNotice;
    private StickerFlow sticker;
    private boolean pendingSticker;
    private int fastOpen,fastSend;
    private long actionAt,openMillis,sendMillis;
    private long openTap,sendTap;
    private QuickClose beforeAction;
    private TimingLog timings;
    private final ArrayList<long[]> names=new ArrayList<>();
    private final ArrayList<long[]> rowsTried=new ArrayList<>();
    private int[] pixels;
    private static final long INTERVAL=650;
    private static final int MAX_WAIT=21000;

    @Override protected void onServiceConnected() {
        super.onServiceConnected();
        wm=getSystemService(WindowManager.class); u=new Ui(this);
        settings=getSharedPreferences("settings",MODE_PRIVATE);
        connected=true; ui.removeCallbacks(watch);ui.post(watch);
    }
    @Override public void onAccessibilityEvent(AccessibilityEvent e) {
        if(connected) {ui.removeCallbacks(watch);ui.post(watch);}
    }
    @Override public void onInterrupt() {leave();}
    @Override public boolean onUnbind(Intent i) {
        connected=false;leave();ui.removeCallbacksAndMessages(null);return super.onUnbind(i);
    }
    @Override public void onDestroy() {
        connected=false;leave();ui.removeCallbacksAndMessages(null);worker.shutdownNow();super.onDestroy();
    }
    private String foreground() {
        if(!connected || !getSystemService(PowerManager.class).isInteractive()
                || getSystemService(KeyguardManager.class).isKeyguardLocked()) return null;
        try {
            AccessibilityNodeInfo root=getRootInActiveWindow();
            if(root==null) return null;
            CharSequence pkg=root.getPackageName();
            int id=root.getWindowId(); root.recycle();
            if(!Setup.game(pkg)) return null;
            boolean focused=false;
            for(AccessibilityWindowInfo w:getWindows()) {
                if(w.getType()==AccessibilityWindowInfo.TYPE_INPUT_METHOD ||
                        (w.getType()==AccessibilityWindowInfo.TYPE_APPLICATION && w.getId()!=id)) return null;
                if(w.isFocused() && w.getId()!=id) return null;
                if(w.getId()==id && w.isFocused() && w.getType()==AccessibilityWindowInfo.TYPE_APPLICATION) focused=true;
            }
            return focused ? pkg.toString() : null;
        } catch(RuntimeException e) {return null;}
    }
    private boolean safe() {return showing && attachedPackage!=null && attachedPackage.equals(foreground());}
    private final Runnable watch=new Runnable() {
        @Override public void run() {
            if(!connected) return;
            // While hidden, skip checking the active window. Keep stop available during a run.
            String pkg=(run!=null || settings.getBoolean(SHOW_OVERLAY,true))?foreground():null;
            if(showing && !attachedPackage.equals(pkg)) leave();
            if(!showing && pkg!=null) {
                attachedPackage=pkg; showing=true;
                setup=new Setup(GiftService.this);toolbar();
            }
            if(run!=null) {
                long now=SystemClock.uptimeMillis();
                if(speedSince>=0 && now-speedSince>SPEED_WAIT) finishRun("이동속도 안내가 계속되어 중지했어요");
                else if(speedSince<0 && now-waitSince>MAX_WAIT) finishRun("화면 확인 시간 초과 · "+run.status());
            }
            ui.removeCallbacks(this); ui.postDelayed(this,run==null?650:300);
        }
    };
    private void leave() {
        showing=false;
        if(run!=null) finishRun("게임 창을 벗어나 중지했어요");
        generation++;remove();attachedPackage=null;setup=null;
    }
    private void remove() {
        if(overlay!=null) {
            try {wm.removeViewImmediate(overlay);} catch(IllegalArgumentException ignored){}
            overlay=null;status=null;
        }
        if(preview!=null) {preview.recycle();preview=null;}
    }
    private void mount(View view,boolean fullscreen) {
        if(!showing) return;
        full=fullscreen;
        int size=full?WindowManager.LayoutParams.MATCH_PARENT:WindowManager.LayoutParams.WRAP_CONTENT;
        params=new WindowManager.LayoutParams(size,size,WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
             WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
             | (full?WindowManager.LayoutParams.FLAG_SECURE:0),PixelFormat.TRANSLUCENT);
        params.gravity=Gravity.TOP|Gravity.LEFT;
        if(!full){params.x=dragX;params.y=dragY;}
        try {wm.addView(view,params);overlay=view;}
        catch(RuntimeException blocked) {leave();}
    }
    private TextView control(String text,int bg,int fg,View.OnClickListener click) {
        TextView v=u.button(text,bg,fg,click);
        v.setMinHeight(u.dp(39));u.pad(v,10,7);v.setTextSize(14);return v;
    }
    private void toolbar() {
        remove(); if(!showing) return;
        if(run==null && !settings.getBoolean(SHOW_OVERLAY,true)) {leave();return;}
        setup=new Setup(this);
        LinearLayout bar=u.row();u.pad(bar,4,4);bar.setBackground(u.shape(0xfa103f37,18));
        TextView handle=u.text("⠿",20,MINT,true);u.pad(handle,7,7);
        handle.setContentDescription("드래그해서 이동");
        handle.setOnTouchListener(new View.OnTouchListener(){
            float sx,sy; int px,py;
            public boolean onTouch(View v,MotionEvent e) {
                if(full||overlay!=bar) return false;
                if(e.getActionMasked()==MotionEvent.ACTION_DOWN) {
                    sx=e.getRawX();sy=e.getRawY();px=params.x;py=params.y;
                } else if(e.getActionMasked()==MotionEvent.ACTION_MOVE) {
                    Rect b=wm.getCurrentWindowMetrics().getBounds();
                    params.x=dragX=Math.max(0,Math.min(b.width()-bar.getWidth(),px+Math.round(e.getRawX()-sx)));
                    params.y=dragY=Math.max(0,Math.min(b.height()-bar.getHeight()-u.dp(55),py+Math.round(e.getRawY()-sy)));
                    wm.updateViewLayout(bar,params);
                }
                return true;
            }
        });
        bar.addView(handle);
        if(run==null) {
            bar.addView(control("등록",PINE,WHITE,v->library()));
            bar.addView(control("확인",PINE,MINT,v->preview(null)));
            u.item(bar,control("시작",GOLD,INK,v->startRun()),3,0);
            TextView hide=u.button("×",PINE,WHITE,v->{
                if(run!=null || overlay!=bar) return;
                settings.edit().putBoolean(SHOW_OVERLAY,false).apply();
                leave();
                note("포고 선물교환에서 ‘게임 위에 버튼 표시’를 켜면 다시 보여요.");
            });
            hide.setContentDescription("게임 위 버튼 숨기기");
            hide.setTextSize(22);hide.setMinWidth(u.dp(48));
            u.item(bar,hide,8,0);
        } else {
            status=u.text("",12,WHITE,true);
            status.setMaxWidth(u.dp(93));status.setMaxLines(3);updateStatus();
            bar.addView(status);
            u.item(bar,control("중지",0xffffddda,RED,v->finishRun("사용자가 중지했어요")),9,0);
        }
        if(run!=null && setup.scan) {
            bar.measure(View.MeasureSpec.UNSPECIFIED,View.MeasureSpec.UNSPECIFIED);
            dragX=Math.max(0,setup.width-bar.getMeasuredWidth());dragY=setup.fit.px(run.opening()?475:800);
        }
        mount(bar,false);
    }
    private void updateStatus() {
        if(status!=null && run!=null && speedSince>=0) {
            status.setText("이동속도 안내\n직접 확인 대기");return;
        }
        if(status!=null && run!=null) status.setText((sticker!=null?"스티커 확인":scanning?(run.opening()?"받은 선물 찾기":"보낼 친구 찾기"):run.status())+"\n열기 "+run.opened()+"  보냄 "+run.sent());
    }
    // Never acknowledge a driver declaration. No stored target or fast-close
    // callback should survive this interruption.
    private void waitForSpeedNotice(int token) {
        if(token!=generation || run==null)return;
        if(speedSince<0) {
            speedSince=SystemClock.uptimeMillis();
            previous=null;positions=null;lastIdentity=null;beforeAction=null;previousPage=0;
            timings.discard();
            updateStatus();
        }
        schedule(token,1000);
    }
    private void library(){
        remove();setup=new Setup(this);
        LinearLayout l=u.column(20,PAPER,0);
        LinearLayout title=u.row();
        u.item(title,u.text("버튼 등록   "+setup.progress(),19,INK,true),0,1);
        title.addView(control("닫기",MINT,GREEN,v->toolbar()));
        u.line(l,title,0);
        u.line(l,u.text(setup.fitLabel()+"  ·  "+setup.noticeSummary(),14,SUB,false),9);
        if(setup.fit.phone)u.line(l,u.button("한 번에 보정",GREEN,WHITE,v->{
            String result=setup.calibrate(this);library();note(result);
        }),9);
        ScrollView sc=new ScrollView(this);
        LinearLayout items=u.column(0,0,0);sc.addView(items);
        for(Mark m:Setup.ORDER) {
            boolean prepared=setup.pins.containsKey(m) || setup.fit.autoNotice(m);
            TextView b=u.button(setup.registrationLabel(m),WHITE,prepared?GREEN:INK,v->preview(m));
            b.setGravity(Gravity.LEFT|Gravity.CENTER_VERTICAL);
            if(setup.pins.containsKey(m))b.setOnLongClickListener(v->{
                setup.refs.edit().putString(m.name(),"").apply();library();return true;
            });
            u.line(items,b,7);
        }
        l.addView(sc,new LinearLayout.LayoutParams(-1,0,1));
        u.line(l,u.text("자동 인식 항목은 따로 등록할 필요가 없어요. 등록한 위치는 길게 눌러 지울 수 있어요.",12,SUB,false),8);
        mount(l,true);
    }
    private void note(String text) {Toast.makeText(this,text,Toast.LENGTH_LONG).show();}
    private void preview(Mark mark) {
        if(!safe()) {leave();return;}
        setup=new Setup(this);remove();
        int token=++generation;
        ui.postDelayed(()->shot(token,bitmap->{
            int w=bitmap.getWidth(),h=bitmap.getHeight();
            if(!setup.compatible(w,h)) {
                bitmap.recycle();error("세로 전체 화면에서 다시 확인해 주세요.");return;
            }
            if(mark==null) {
                if(setup.pins.isEmpty()) {bitmap.recycle();error("먼저 버튼을 등록하세요.");return;}
                analyze(bitmap,token,true);
            } else {
                preview=bitmap;
                mount(new FramePicker(this,bitmap,mark,setup,this::toolbar),true);
            }
        }),350);
    }
    private void error(String why) {
        if(run!=null) finishRun(why);
        else {generation++;note(why);toolbar();}
    }
    private interface Capture { void accept(Bitmap b); }
    private void shot(int token,Capture next) {
        if(token!=generation) return;
        if(!safe()) {leave();return;}
        long now=SystemClock.uptimeMillis();
        long delay=lastShot+(run!=null && !run.opening()?360:400)-now;
        if(delay>0) {ui.postDelayed(()->shot(token,next),delay);return;}
        lastShot=now;
        try {
            takeScreenshot(Display.DEFAULT_DISPLAY,getMainExecutor(),new TakeScreenshotCallback(){
                @Override public void onSuccess(ScreenshotResult result) {
                    Bitmap copy=null;
                    try(HardwareBuffer buffer=result.getHardwareBuffer()) {
                        if(token!=generation) return;
                        if(!safe()) {leave();return;}
                        Bitmap hw=Bitmap.wrapHardwareBuffer(buffer,result.getColorSpace());
                        if(hw!=null) {copy=hw.copy(Bitmap.Config.ARGB_8888,false);hw.recycle();}
                    } catch(RuntimeException ignored){}
                    if(copy==null) {error("화면 캡처 실패");return;}
                    if(copy.getHeight()<=copy.getWidth()) {copy.recycle();error("세로 화면에서 사용하세요.");return;}
                    next.accept(copy);
                }
                @Override public void onFailure(int code) {
                    if(token==generation) error("화면을 확인할 수 없어요 ("+code+")");
                }
            });
        } catch(RuntimeException e) {error("화면 인식 권한을 확인하세요.");}
    }

    private void startRun() {
        if(!safe()) {leave();return;}
        setup=new Setup(this);
        Mark missing=setup.missing();
        if(missing!=null) {note("등록 필요 · "+Setup.label(missing)+" ("+setup.progress()+")");library();return;}
        if(!setup.willOpen() && !setup.willSend()) {note("앱에서 처리할 수를 설정하세요.");return;}
        run=new Flow(setup.visits,setup.opens,setup.sends,setup.available,setup.daily,setup.allStock,setup.allowFull);
        transientNotice=null;
        int token=++generation;
        previous=null;positions=null;names.clear();rowsTried.clear();
        scanning=sendScanFromTop=false;lastPage=previousPage=0;pages=repeats=attachedCount=lastSentOnlyRows=0;
        sticker=null;lastIdentity=null;pendingSticker=false;fastOpen=fastSend=0;
        actionAt=openMillis=sendMillis=openTap=sendTap=0;
        beforeAction=null;timings=new TimingLog();speedSince=-1;
        started=waitSince=SystemClock.uptimeMillis();
        toolbar();
        schedule(token,900);
    }
    private void finishRun(String why) {
        if(run==null) return;
        String result=why+(run.notice().isEmpty()?"":"\n"+run.notice())
            +"\n열기 "+run.opened()+"개   ·   보내기 "+run.sent()+"개   ·   스티커 "+attachedCount+"개";
        if(setup.quick) result+="\n닫기 시도  ·  열기 "+fastOpen+"회   보내기 "+fastSend+"회";
        if(fastOpen+fastSend>0) {
            result+="\n닫기까지 평균";
            if(fastOpen>0)result+="   열기 "+(openTap/fastOpen)+" ms";
            if(fastSend>0)result+="   보내기 "+(sendTap/fastSend)+" ms";
        }
        if(run.opened()+run.sent()>0) {
            result+="\n상세 화면 복귀까지 평균";
            if(run.opened()>0) result+=String.format(Locale.KOREA,"  열기 %.1f초",openMillis/(1000.0*run.opened()));
            if(run.sent()>0) result+=String.format(Locale.KOREA,"  보내기 %.1f초",sendMillis/(1000.0*run.sent()));
        }
        setup.prefs.edit().putString("last",result).putString("timings",timings.report()).apply();
        timings=null;speedSince=-1;
        generation++;run=null;previous=null;positions=null;names.clear();rowsTried.clear();pixels=null;lastIdentity=null;
        dragX=dragY=0;sticker=null;scanning=false;lastPage=previousPage=0;
        if(showing) {note(result);toolbar();}
    }
    private void schedule(int token,long delay) {
        ui.postDelayed(()->{
            if(run==null || token!=generation) return;
            if(SystemClock.uptimeMillis()-started>45*60*1000L) {finishRun("45분 제한에 도달했어요");return;}
            shot(token,b->{
                if(!setup.compatible(b.getWidth(),b.getHeight())) {
                    b.recycle();finishRun("화면 크기가 변경됐어요");return;
                }
                analyze(b,token,false);
            });
        },delay);
    }
    private void analyze(Bitmap bitmap,int token,boolean inspect) {
        Setup saved=setup;
        long observed=SystemClock.uptimeMillis();
        boolean identity=!inspect && run.needsIdentity();
        boolean opening=!inspect && run.opening();
        boolean lookForNotice=inspect || (!scanning && sticker==null && run.maySeeNotice());
        ArrayList<long[]> attempted=new ArrayList<>(rowsTried);
        int count=bitmap.getWidth()*bitmap.getHeight();
        if(pixels==null || pixels.length!=count) pixels=new int[count];
        int[] frame=pixels;
        worker.execute(()->{
            try {
                bitmap.getPixels(frame,0,saved.width,0,0,saved.width,saved.height);
                bitmap.recycle();
                if(SpeedNotice.visible(frame,saved.width,saved.height)) {
                    Arrays.fill(frame,0);
                    ui.post(()->{
                        if(token!=generation)return;
                        if(!safe()){leave();return;}
                        if(inspect) {
                            pixels=null;note("이동속도 안내는 안전한 곳에서 직접 확인해 주세요.");toolbar();
                        } else waitForSpeedNotice(token);
                    });
                    return;
                }
                Hits hits=saved.fit.recognize(frame);
                EnumSet<Mark> seen=hits.seen;
                Pin title=hits.actual.get(Mark.BAG);
                int bag=title==null || !saved.fit.phone?-2:
                        GiftStock.inspect(frame,saved.width,saved.height,title.y);
                if(bag==0) seen.add(Mark.EMPTY);
                Notice notice=Notice.NONE;
                if(lookForNotice && saved.fit.phone &&
                        !seen.contains(Mark.HEADER) && !seen.contains(Mark.LIST) && !seen.contains(Mark.DRAWER)
                        && !seen.contains(Mark.SEND) && !seen.contains(Mark.BAG)) {
                    if(notices==null) notices=NoticeFont.create();
                    notice=notices.read(frame,saved.width,saved.height);
                    if(notice.kind!=null)seen.add(notice.kind);
                }
                if(seen.contains(Mark.FULL) || seen.contains(Mark.DAILY) || seen.contains(Mark.LIMIT)){
                    if(notice.ackY>0)seen.add(Mark.ACK);
                    if(notice.continueY>0)seen.add(Mark.CONTINUE_FULL);
                } else {
                    seen.remove(Mark.ACK);seen.remove(Mark.CONTINUE_FULL);
                }
                Notice detected=notice;
                Pin id=saved.pins.get(Mark.IDENTITY);
                long[] signature=identity && Flow.plainProfile(seen)
                    ? Fingerprint.of(frame,saved.width,saved.height,id.x,id.y,id.w,id.h):null;
                boolean list=saved.scan && (seen.contains(Mark.HEADER) || seen.contains(Mark.LIST)) &&
                        seen.contains(opening?Mark.LOW:saved.available?Mark.AVAILABLE:Mark.AZ);
                Candidate.Scan rows=list?Candidate.scan(frame,saved.width,saved.height,opening,attempted):Candidate.Scan.NONE;
                long page=list?Inbox.page(frame,saved.width,saved.height):0;
                int stock=seen.contains(Mark.POKEMON) && seen.contains(Mark.CATEGORY) && seen.contains(Mark.DRAWER)
                          ?stickerSlot(frame,saved,hits.actual.get(Mark.POKEMON)):-2;
                Pin close=saved.pins.get(Mark.DISMISS);
                QuickClose ribbon=(close!=null && saved.quick && (seen.contains(Mark.OPEN) || seen.contains(Mark.SEND)))
                        ?QuickClose.sample(frame,saved.width,saved.height,close.x,close.y):null;
                Arrays.fill(frame,0);
                ui.post(()->{
                    if(token!=generation) return;
                    if(!safe()) {leave();return;}
                    if(inspect) {
                        pixels=null;
                        StringJoiner summary=new StringJoiner(" · ");
                        for(Mark m:seen) summary.add(Setup.label(m));
                        note(saved.fitLabel()+"\n"+(seen.isEmpty()?"일치하는 표시가 없어요":"인식됨  "+summary));
                        toolbar();return;
                    }
                    if(run!=null) {
                        if(speedSince>=0) {
                            // process() requires two new matching observations before any action.
                            speedSince=-1;waitSince=SystemClock.uptimeMillis();updateStatus();
                        }
                        if(Flow.plainProfile(seen))timings.profile(observed);
                        beforeAction=ribbon;
                        process(token,hits,signature,rows,page,stock,bag,detected);
                    }
                });
            } catch(RuntimeException e) {
                if(!bitmap.isRecycled()) bitmap.recycle();
                Arrays.fill(frame,0);
                ui.post(()->{if(token==generation) error("화면 처리 오류");});
            }
        });
    }
    private static int stickerSlot(int[] frame,Setup saved,Pin tab) {
        if(tab.fitted)return StickerStock.choose(frame,saved.width,saved.height,tab.y);
        return StickerStock.choose(frame,saved.width,saved.height);
    }
    private void process(int token,Hits hits,long[] signature,Candidate.Scan rows,long page,int stock,int bag,Notice notice) {
        EnumSet<Mark> seen=hits.seen;
        Candidate candidate=rows.choice;
        // Use the real search controls, before resume can add a synthetic LIST mark.
        int sentOnlyRows=rows.sentOnlyRows(seen,!run.opening() && setup.available,sendScanFromTop);
        int avatarY=candidate==null?0:candidate.y;
        // Remember an auto-disappearing warning, never authorize taps from a stale frame.
        if(run.opening() && run.maySeeNotice() && !scanning) {
            if(seen.contains(Mark.DAILY) || seen.contains(Mark.LIMIT)) transientNotice=Mark.DAILY;
            else if(seen.contains(Mark.FULL) && !setup.allowFull) transientNotice=Mark.FULL;
        }
        boolean stable=seen.equals(previous) && hits.samePositions(positions) && Math.abs(lastY-avatarY)<=5 && lastStock==stock &&
                lastBag==bag && lastAckY==notice.ackY && lastContinueY==notice.continueY &&
                sentOnlyRows==lastSentOnlyRows && (page==0 || previousPage==page) && ((signature==null && lastIdentity==null)
                || (signature!=null && lastIdentity!=null && Fingerprint.similar(signature,lastIdentity)));
        positions=hits;
        if(!stable) {
            previous=seen; previousPage=page;lastY=avatarY;lastStock=stock;lastIdentity=signature;
            lastSentOnlyRows=sentOnlyRows;
            lastBag=bag;lastAckY=notice.ackY;lastContinueY=notice.continueY;
            schedule(token,INTERVAL);return;
        }
        previous=null;lastIdentity=null;
        if(sticker!=null) {doSticker(token,seen,stock);return;}
        if(transientNotice!=null) {
            if(!seen.contains(transientNotice) && !seen.contains(Mark.LIMIT))
                run.step(EnumSet.of(transientNotice),false);
            transientNotice=null;
        }
        if(seen.contains(Mark.DRAWER) || seen.contains(Mark.POKEMON) || seen.contains(Mark.CATEGORY)) {
            finishRun("스티커 창을 확인하세요");return;
        }
        boolean header=seen.contains(Mark.HEADER);
        boolean list=seen.contains(Mark.LIST);
        Mark order=run.opening()?Mark.LOW:setup.available?Mark.AVAILABLE:Mark.AZ;
        if(scanning) {
            if((!header && !list) || !seen.contains(order) || seen.contains(Mark.BY_LEVEL)
                    || seen.contains(Mark.BY_AVAILABLE) || seen.contains(Mark.BY_NAME)
                    || seen.contains(Mark.PROFILE) || seen.contains(Mark.OPEN)) {
                schedule(token,INTERVAL);return;
            }
            if(candidate!=null) {
                scanning=false;lastPage=0;repeats=0;
                rowsTried.add(candidate.mark);updateStatus();
                tap(token,Math.round(setup.width*.15f),avatarY);return;
            }
            if(sentOnlyRows>0) {finishRun("더 이상 선물을 보낼 친구가 없어요");return;}
            if(page==lastPage) repeats++;else repeats=0;
            if(repeats<2 && pages<175) {
                pages++;lastPage=page;updateStatus();
                int x=setup.fit.px(250);
                int bottom=setup.fit.fromBottom(520);
                int top=Math.max(setup.fit.px(640),bottom-setup.fit.px(900));
                perform(token,x,bottom,x,top,820,980);return;
            }
            scanning=false;
            if(!run.opening()) {finishRun("보낼 친구 확인 완료");return;}
            run.finishScanning();
        }
        // The fixed header and verified sort button survive scrolling.
        boolean resume=setup.scan && header && seen.contains(order);
        if(resume || (header && !list && (pages>0 || run.visited()>0))) seen.add(Mark.LIST);
        boolean repeated=false;
        if(run.needsIdentity() && Flow.plainProfile(seen)) {
            if(signature==null) {finishRun("이름 영역을 다시 등록하세요");return;}
            for(long[] item:names) if(Fingerprint.similar(item,signature)){repeated=true;break;}
            if(!repeated) names.add(signature);
        }
        boolean phase=run.opening();
        int sentBefore=run.sent(),openedBefore=run.opened();
        if(bag==-1 && !seen.contains(Mark.EMPTY)) {schedule(token,INTERVAL);return;}
        Action action=run.step(seen,repeated);
        if(run.opened()>openedBefore || run.sent()>sentBefore)timings.confirm();
        if(action==Action.ACK || action==Action.CONTINUE_FULL || phase!=run.opening())timings.discard();
        if(action==Action.PICK && bag==1)run.lastGift();
        if(run.opened()>openedBefore) openMillis+=SystemClock.uptimeMillis()-actionAt;
        if(run.sent()>sentBefore) {
            sendMillis+=SystemClock.uptimeMillis()-actionAt;
            if(pendingSticker) attachedCount++;
            pendingSticker=false;
        }
        if(phase!=run.opening()) {
            names.clear();rowsTried.clear();lastPage=0;pages=repeats=0;sendScanFromTop=false;
            if(setup.scan && overlay!=null && params.y==setup.fit.px(475)){
                params.y=dragY=setup.fit.px(800);
                wm.updateViewLayout(overlay,params);
            }
        }
        updateStatus();
        if(action==Action.WAIT) {schedule(token,INTERVAL);return;}
        if(action==Action.STOP || action==Action.DONE) {finishRun(run.status());return;}
        if(action==Action.ACK || action==Action.CONTINUE_FULL){
            boolean accept=action==Action.CONTINUE_FULL;
            if(accept)actionAt=SystemClock.uptimeMillis();
            int y=accept?notice.continueY:notice.ackY;
            if(y>0)tap(token,setup.width/2,y);
            else hit(token,accept?Mark.CONTINUE_FULL:Mark.ACK);
            return;
        }
        if(action==Action.FIRST && !list && !resume) {finishRun("목록 맨 위에서 시작하세요");return;}
        if(setup.scan) {
            if(action==Action.FIRST && (header || list)) {
                if(sentOnlyRows>0) {finishRun("더 이상 선물을 보낼 친구가 없어요");return;}
                sendScanFromTop=!run.opening() && setup.available && list && seen.contains(Mark.AVAILABLE);
                scanning=true;waitSince=SystemClock.uptimeMillis();updateStatus();
                schedule(token,INTERVAL);return;
            }
            if(action==Action.NEXT) {
                scanning=true;updateStatus();hit(token,Mark.CLOSE);return;
            }
        }
        if(action==Action.NEXT) {
            int w=setup.width,y=Math.round(setup.height*0.56f);
            perform(token,Math.round(w*.843f),y,Math.round(w*.093f),y,230,1600);return;
        }
        if(action==Action.SEND) {
            if(seen.contains(Mark.APPLIED)) {finishRun("예상하지 못한 스티커가 있어요");return;}
            if(setup.stickers && seen.contains(Mark.STICKER)) {
                sticker=new StickerFlow();updateStatus();doSticker(token,seen,stock);return;
            }
        }
        Mark key=action==Action.SORT?(run.opening()?Mark.LOW:setup.available?Mark.AVAILABLE:Mark.AZ)
            :Mark.valueOf(action.name());
        if(action==Action.ACTIVE && seen.contains(Mark.ACTIVE_ALT)) key=Mark.ACTIVE_ALT;
        hit(token,key);
    }
    private void doSticker(int token,EnumSet<Mark> seen,int stock) {
        switch(sticker.step(seen,stock)) {
            case ADD: hit(token,Mark.STICKER);break;
            case TAB: hit(token,Mark.CATEGORY);break;
            case CHOOSE:
                Pin tab=positions.actual.get(Mark.POKEMON);
                int y=tab.fitted?StickerStock.y(stock,setup.width,setup.height,tab.y):StickerStock.y(stock,setup.height);
                tap(token,StickerStock.x(stock,setup.width),y);break;
            case CLOSE: tap(token,setup.width/2,setup.fit.fromBottom(122));break;
            case WAIT: schedule(token,INTERVAL);break;
            case READY:
                pendingSticker=sticker.attached();sticker=null;updateStatus();hit(token,Mark.SEND);break;
            default: finishRun("스티커 선택을 확인할 수 없어요");
        }
    }
    private void hit(int token,Mark target) {
        Pin p=setup.fit.target(positions,target);
        if(p==null) {finishRun("등록 필요 · "+Setup.label(target));return;}
        if(target==Mark.OPEN || target==Mark.SEND) {
            actionAt=SystemClock.uptimeMillis();
            perform(token,p.x,p.y,p.x,p.y,85,1150,target);return;
        }
        tap(token,p.x,p.y);
    }
    private void tap(int token,int x,int y) {perform(token,x,y,x,y,85,1150);}
    private void watchMotion(int token,Mark target,QuickClose original,QuickClose.Descent descent,long releasedAt) {
        if(token!=generation || run==null) return;
        if(SystemClock.uptimeMillis()-releasedAt>QuickClose.LAST_CHECK) {schedule(token,0);return;}
        shot(token,bitmap->{
            int w=bitmap.getWidth(),h=bitmap.getHeight();
            if(!setup.compatible(w,h)) {bitmap.recycle();finishRun("화면 크기가 변경됐어요");return;}
            Pin close=setup.pins.get(Mark.DISMISS);
            int[] a=pixels;
            QuickClose current;
            try {
                bitmap.getPixels(a,0,w,0,0,w,h);
                if(SpeedNotice.visible(a,w,h)) {waitForSpeedNotice(token);return;}
                current=QuickClose.sample(a,w,h,close.x,close.y);
                if(target==Mark.OPEN && notices!=null && Notice.banner(a,w,h)) {
                    Mark warning=notices.read(a,w,h).kind;
                    if(warning==Mark.DAILY || (warning==Mark.FULL && !setup.allowFull)) transientNotice=warning;
                }
            } finally {bitmap.recycle();Arrays.fill(a,0);}
            long observed=SystemClock.uptimeMillis();
            timings.sample(observed,current);
            if(transientNotice!=null) {timings.discard();schedule(token,0);return;}
            if(observed-releasedAt>QuickClose.LAST_CHECK) {schedule(token,0);return;}
            int lead=target==Mark.SEND?descent.delay(current):original.openDelay(current);
            if(lead<0) {
                ui.postDelayed(()->watchMotion(token,target,original,descent,releasedAt),60);return;
            }
            long age=observed-lastShot;
            int extra=setup.prefs.getInt(target==Mark.OPEN?"delayOpen":"delayDrop",0);
            long wait=Math.max(0,lead-age)+extra;
            if(age>200 || wait+age>600) {schedule(token,0);return;}
            ui.postDelayed(()->{
                if(token!=generation || run==null) return;
                long elapsed=SystemClock.uptimeMillis()-releasedAt;
                if(elapsed>observed-releasedAt+wait+120 ||
                        !QuickClose.permitted(target,elapsed,close.x,close.y,w,h)) {schedule(token,0);return;}
                if(perform(token,close.x,close.y,close.x,close.y,65,480,null)) {
                    timings.tap(releasedAt+elapsed);
                    if(target==Mark.OPEN) {fastOpen++;openTap+=elapsed;} else {fastSend++;sendTap+=elapsed;}
                }
            },wait);
        });
    }
    private void perform(int token,int x,int y,int endX,int endY,int duration,int delay) {
        perform(token,x,y,endX,endY,duration,delay,null);
    }
    private boolean perform(int token,int x,int y,int endX,int endY,int duration,int delay,Mark quickAfter) {
        if(token!=generation || run==null || speedSince>=0) return false;
        if(!safe()) {leave();return false;}
        if(x<0 || x>=setup.width || y<0 || y>=setup.height || endX<0 || endX>=setup.width
                || endY<0 || endY>=setup.height) {finishRun("화면 밖의 위치여서 중지했어요");return false;}
        waitSince=SystemClock.uptimeMillis();
        if(overlay!=null) {
            int[] pos=new int[2];overlay.getLocationOnScreen(pos);
            Rect control=new Rect(pos[0],pos[1],pos[0]+overlay.getWidth(),pos[1]+overlay.getHeight());
            if(control.intersects(Math.min(x,endX)-2,Math.min(y,endY)-2,
                    Math.max(x,endX)+2,Math.max(y,endY)+2)) {
                finishRun("중지 버튼이 가린 위치를 확인해 주세요");return false;
            }
        }
        Path path=new Path();path.moveTo(x,y);
        if(x!=endX || y!=endY) path.lineTo(endX,endY);
        GestureDescription g=new GestureDescription.Builder().addStroke(
            new GestureDescription.StrokeDescription(path,0,duration)).build();
        try {
            boolean accepted=dispatchGesture(g,new GestureResultCallback(){
                @Override public void onCompleted(GestureDescription event) {
                    if(token!=generation || run==null) return;
                    if(quickAfter==null) {schedule(token,delay);return;}
                    long releasedAt=SystemClock.uptimeMillis();
                    timings.begin(quickAfter,releasedAt);
                    QuickClose sample=beforeAction;
                    if(!setup.quick || sample==null || !setup.pins.containsKey(Mark.DISMISS)) {
                        schedule(token,delay);return;
                    }
                    QuickClose.Descent descent=new QuickClose.Descent(sample);
                    ui.postDelayed(()->watchMotion(token,quickAfter,sample,descent,releasedAt),
                            quickAfter==Mark.SEND?390:530);
                }
                @Override public void onCancelled(GestureDescription event) {
                    if(token==generation) finishRun("터치가 취소됐어요");
                }
            },ui);
            if(!accepted) finishRun("터치를 실행할 수 없어요");
            return accepted;
        } catch(RuntimeException e) {finishRun("터치 권한을 확인하세요");return false;}
    }
}
