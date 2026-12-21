package kr.local.giftloop;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.EnumMap;
import kr.local.giftloop.ScreenFit.Pin;
import java.util.Properties;
import java.io.*;
import static kr.local.giftloop.Flow.Mark.*;
import kr.local.giftloop.Flow.Mark;

/** Only the marked UI samples and touch positions persist, never full frames or names. */
final class Setup {
    static final String PLAY = "com.nianticlabs.pokemongo";
    static final String GALAXY = PLAY + ".ares";
    static final Mark[] ORDER = {
        LIST, FIRST, LOW, AZ, BY_LEVEL, BY_NAME, PROFILE, IDENTITY, CLOSE, OPEN, DISMISS,
        ACTIVE, BAG, PICK, SEND, GIFT, LIMIT, FULL, ACK, CONTINUE_FULL, EMPTY, HEADER, BY_AVAILABLE, AVAILABLE,
        PROFILE_ALT, ACTIVE_ALT, STICKER, DRAWER, CATEGORY, POKEMON, APPLIED
    };
    static final int VISITS = 5, OPENS = 5, SENDS = 5;
    final SharedPreferences prefs, refs;
    final ScreenFit fit;
    final EnumMap<Mark, Pin> pins;
    int width, height, visits, opens, sends;
    boolean available, stickers, scan, quick, daily, allStock, allowFull;

    Setup(Context context) {
        prefs=context.getSharedPreferences("settings",Context.MODE_PRIVATE);
        android.graphics.Rect bounds=context.getSystemService(android.view.WindowManager.class)
                .getMaximumWindowMetrics().getBounds();
        width=Math.min(bounds.width(),bounds.height());
        height=Math.max(bounds.width(),bounds.height());
        fit=new ScreenFit(width,height);
        // Keep the old native registrations. Each new display size gets its own overrides.
        SharedPreferences legacy=context.getSharedPreferences("targets",Context.MODE_PRIVATE);
        refs=(legacy.getInt("width",0)==width && legacy.getInt("height",0)==height
              || legacy.getInt("width",0)==0 && legacy.getBoolean("seed1",false) && fit.reference())
                ?legacy:context.getSharedPreferences("targets_"+width+"x"+height,Context.MODE_PRIVATE);
        if("482,738,25,24,".equals(refs.getString("FIRST","")) && width==1080)
            refs.edit().putString("FIRST","162,743,25,24,").apply();
        Properties defaults=refs.getBoolean("seed1",false)?new Properties():defaults(context);
        fit.load(defaults,refs.getAll(),ORDER);
        pins=fit.pins;
        visits=prefs.getInt("visits",VISITS);
        opens=prefs.getInt("opens",OPENS);
        sends=prefs.getInt("sends",SENDS);
        daily=prefs.getBoolean("daily",true);
        allStock=prefs.getBoolean("allStock",true);
        allowFull=prefs.getBoolean("allowFull",false);
        available=prefs.getBoolean("available",true) && pins.containsKey(AVAILABLE) && pins.containsKey(BY_AVAILABLE);
        stickers=prefs.getBoolean("stickers",false);
        scan=pins.containsKey(HEADER) && fit.phone;
        quick=prefs.getBoolean("quick",true);
    }
    private static Properties defaults(Context context) {
        Properties defaults=new Properties();
        try(InputStream data=context.getAssets().open("buttons.txt")) {
            defaults.load(data);
        } catch(IOException|IllegalArgumentException missing) {defaults.clear();}
        return defaults;
    }
    String calibrate(Context context) {
        if(!fit.phone)return "이 화면 비율에서는 직접 등록이 필요해요.";
        Properties base=defaults(context);
        if(base.isEmpty())return "기본 버튼 정보를 불러올 수 없어요.";
        java.util.EnumSet<Mark> restored=fit.missingDefaults(base,ORDER);
        if(!restored.isEmpty()) {
            SharedPreferences.Editor edit=refs.edit().remove("seed1");
            for(Mark m:restored)edit.remove(m.name());
            edit.apply();
        }
        Setup fresh=new Setup(context);
        Mark missing=fresh.missing();
        return width+" × "+height+" 보정 완료\n"+(missing==null?"필수 버튼 "+fresh.progress():"등록 필요 · "+label(missing))
                +"  ·  "+fresh.noticeSummary()+(restored.isEmpty()?"":"\n기본 버튼 "+restored.size()+"개를 복원했어요.");
    }
    String noticeSummary() {
        return fit.phone?"안내 "+fit.noticeCount()+"개 자동 인식":"안내 직접 등록";
    }
    String registrationLabel(Mark m) {
        if(fit.autoNotice(m))return label(m)+(pins.containsKey(m)?"  ·  직접 등록 + 자동 인식":"  ·  자동 인식");
        if(m==GIFT && !pins.containsKey(m))return label(m)+"  ·  필요 시 등록";
        return (pins.containsKey(m)?"✓  ":"○  ")+label(m)+(required(m)?"":"  ·  선택");
    }
    String fitLabel() {
        String mode=fit.automatic()?"자동 보정":pins.isEmpty()?"직접 등록 필요":fit.reference()?"기본 해상도":"직접 등록";
        return mode+"  ·  "+width+" × "+height;
    }
    static boolean game(CharSequence pkg) {
        return pkg!=null && (PLAY.contentEquals(pkg) || GALAXY.contentEquals(pkg));
    }
    static boolean sample(Mark m) {
        return ScreenFit.sample(m);
    }
    boolean willOpen() {return daily || opens>0;}
    boolean willSend() {return allStock || sends>0;}
    boolean required(Mark m) {
        switch (m) {
            case GIFT: case LIMIT: case FULL: case ACK: case CONTINUE_FULL: case EMPTY:
            case HEADER: case ACTIVE_ALT: case PROFILE_ALT: return false;
            case BY_AVAILABLE: case AVAILABLE: return willSend() && available;
            case STICKER: case DRAWER: case CATEGORY: case POKEMON: case APPLIED: return willSend() && stickers;
            case LOW: case BY_LEVEL: return willOpen();
            case AZ: case BY_NAME: return willSend() && !available;
            case ACTIVE: case BAG: case PICK: case SEND: return willSend();
            default: return true;
        }
    }
    Mark missing() {
        for(Mark m:ORDER) if(required(m) && !pins.containsKey(m)) return m;
        return null;
    }
    String progress() {
        int done=0,total=0;
        for(Mark m:ORDER) if(required(m)) { total++; if(pins.containsKey(m)) done++; }
        return done+" / "+total;
    }
    boolean compatible(int w,int h) {return width==w && height==h;}
    void save(Mark m, Pin p, int w, int h) {
        pins.put(m,p);
        width=w; height=h;
        refs.edit().putInt("width",w).putInt("height",h).putString(m.name(),p.pack()).apply();
    }
    static String label(Mark m) {
        switch(m) {
            case LIST: return "목록 표시";
            case FIRST: return "첫 프렌드";
            case LOW: return "우정도 낮은 순";
            case AZ: return "이름 오름차순";
            case BY_LEVEL: return "메뉴 · 우정도";
            case BY_NAME: return "메뉴 · 이름";
            case PROFILE: return "상세 표시";
            case IDENTITY: return "이름 영역";
            case CLOSE: return "상세 닫기";
            case OPEN: return "열기";
            case DISMISS: return "받은 선물 닫기";
            case ACTIVE: return "선물 보내기";
            case BAG: return "선물 목록 표시";
            case PICK: return "맨 위 선물";
            case SEND: return "최종 보내기";
            case LIMIT: return "한도 안내";
            case DAILY: return "일일 열기 한도";
            case FULL: return "가방 가득 참";
            case ACK: return "안내 닫기";
            case CONTINUE_FULL: return "가득 차도 열기";
            case EMPTY: return "보낼 선물 없음";
            case GIFT: return "받은 선물 아이콘";
            case HEADER: return "프렌드 탭 제목";
            case AVAILABLE: return "보낼 수 있는 순";
            case BY_AVAILABLE: return "메뉴 · 선물 보낼 수 있음";
            case PROFILE_ALT: return "상세 표시 · 4개 버튼";
            case ACTIVE_ALT: return "선물 보내기 · 4개 버튼";
            case STICKER: return "스티커 추가";
            case DRAWER: return "스티커 창";
            case CATEGORY: return "포켓몬 탭";
            case POKEMON: return "포켓몬 탭 선택 표시";
            case APPLIED: return "스티커 변경";
            default: throw new AssertionError();
        }
    }
    static String tip(Mark m) {
        switch(m) {
            case LIST: return "프렌드 목록에서 고정된 검색 아이콘을 표시하세요. 인원수는 빼세요.";
            case FIRST: return "목록 맨 위에서 첫 친구의 동그란 아바타 가운데를 찍으세요.";
            case LOW: return "우정도가 낮은 순으로 직접 정렬한 뒤, 목록의 정렬 버튼 그림과 방향 화살표를 함께 감싸세요.";
            case AZ: return "이름 오름차순으로 직접 정렬한 뒤, 목록의 정렬 버튼 그림과 방향 화살표를 함께 감싸세요.";
            case BY_LEVEL: return "정렬 메뉴를 연 상태에서 우정레벨 항목의 글자만 감싸세요. 화살표는 빼세요.";
            case BY_NAME: return "정렬 메뉴의 이름 항목 글자를 감싸세요. 별명 항목은 제외하세요.";
            case PROFILE: return "친구 상세 화면에서 항상 같은 위치의 대전 등 고정 글자를 선택하세요. 누르지 않고 인식에만 써요.";
            case IDENTITY: return "친구 상세에서 트레이너 이름 한 줄을 감싸세요. 글자 저장 없이 중복 확인에만 써요.";
            case CLOSE: return "친구 상세에서 목록으로 돌아가는 닫기(×) 중앙을 찍으세요.";
            case OPEN: return "받은 선물을 열기 직전, 열기 버튼의 글자와 배경 일부를 감싸세요.";
            case DISMISS: return "받은 선물을 열지 않고 닫는 × 중앙을 찍으세요.";
            case ACTIVE: return "보낼 수 있는 친구의 색이 선명한 선물 보내기 아이콘을 감싸세요. 회색 아이콘은 안 돼요.";
            case BAG: return "보낼 선물을 고르는 목록에서 변하지 않는 제목 글자를 감싸세요. 개수와 장소는 빼세요.";
            case PICK: return "보낼 선물 목록에서 첫 번째 선물의 중앙을 찍으세요. 항상 맨 위 선물을 보냅니다.";
            case SEND: return "일반 선물의 마지막 보내기 버튼 글자를 감싸세요. 스티커나 구매 버튼은 제외하세요.";
            case GIFT: return "받은 선물을 먼저 눌러야 열기 화면이 나온다면 그 아이콘을 감싸세요.";
            case HEADER: return "스크롤해도 고정되는 프렌드 제목 글자만 감싸세요.";
            case AVAILABLE: return "선물을 보낼 수 있는 순서로 정렬한 뒤 오른쪽 아래 정렬 아이콘과 화살표를 감싸세요.";
            case BY_AVAILABLE: return "정렬 메뉴 안의 선물 보낼 수 있음 글자를 감싸세요.";
            case PROFILE_ALT: return "상세 버튼이 4개인 프렌드의 선물 보내기 글자를 감싸세요.";
            case ACTIVE_ALT: return "상세 버튼이 4개인 프렌드의 활성 선물 아이콘을 감싸세요.";
            case STICKER: return "보내기 직전 스티커 추가 글자를 선택하세요.";
            case DRAWER: return "스티커 목록 상단의 CHECK! 글자만 선택하세요.";
            case CATEGORY: return "스티커 분류 중 포켓몬 글자만 선택하세요.";
            case POKEMON: return "포켓몬 탭을 선택한 뒤 바로 아래의 청록색 밑줄만 감싸세요.";
            case APPLIED: return "스티커를 붙인 뒤 스티커 변경 글자를 선택하세요.";
            case LIMIT: return "오늘 열 수 있는 선물 수를 초과했다는 문구만 감싸세요.";
            case FULL: return "도구 가방이 가득 찼다는 문구만 감싸세요.";
            case ACK: return "한도나 가방 안내를 닫는 취소 또는 닫기 버튼만 감싸세요. 열기나 구매는 안 돼요.";
            case CONTINUE_FULL: return "가방이 가득 차도 선물을 여는 버튼 글자만 감싸세요. 가방 관리나 구매는 안 돼요.";
            case EMPTY: return "보낼 선물이 없다는 문구만 감싸세요.";
            default: throw new AssertionError();
        }
    }
}
