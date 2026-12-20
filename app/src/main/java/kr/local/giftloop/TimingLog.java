package kr.local.giftloop;

import java.util.ArrayDeque;
import java.util.Iterator;

/** One run, on the service thread. Retain only scalar measurements from confirmed actions. */
final class TimingLog {
    private static final int PER_MARK=10, MAX_SAMPLES=7;
    private final ArrayDeque<Attempt> recent=new ArrayDeque<>(2*PER_MARK);
    private Attempt pending;
    private int confirmed;

    private static final class Attempt {
        final Flow.Mark mark;
        final long start;
        final long[] elapsed=new long[MAX_SAMPLES];
        final int[] y=new int[MAX_SAMPLES], count=new int[MAX_SAMPLES];
        final boolean[] animation=new boolean[MAX_SAMPLES];
        int samples, number;
        long tap=-1, profile=-1;

        Attempt(Flow.Mark mark,long start) {
            this.mark=mark;
            this.start=start;
        }
    }

    void begin(Flow.Mark mark,long now) {
        pending=mark==Flow.Mark.OPEN || mark==Flow.Mark.SEND ? new Attempt(mark,now) : null;
    }

    void sample(long now,QuickClose sample) {
        Attempt a=pending;
        if(a==null || sample==null || now<a.start || a.samples==MAX_SAMPLES)return;
        int index=a.samples++;
        a.elapsed[index]=now-a.start;
        a.y[index]=sample.y;
        a.count[index]=sample.count;
        a.animation[index]=sample.animation;
    }

    void tap(long now) {
        if(pending!=null && pending.tap<0 && now>=pending.start) pending.tap=now-pending.start;
    }

    void profile(long now) {
        if(pending!=null && pending.profile<0 && now>=pending.start) pending.profile=now-pending.start;
    }

    void confirm() {
        if(pending==null)return;
        int same=0;
        for(Iterator<Attempt> it=recent.iterator();it.hasNext();) {
            if(it.next().mark==pending.mark && ++same==PER_MARK) {it.remove();break;}
        }
        pending.number=++confirmed;
        recent.addFirst(pending);
        pending=null;
    }

    void discard() {pending=null;}

    String report() {
        if(recent.isEmpty())return "";
        StringBuilder out=new StringBuilder("최근 동작 · 버튼에서 손을 뗀 뒤 경과 시간(ms)\n")
                .append("×는 닫기 시도, 복귀는 친구 상세가 처음 보인 시점이에요.\n")
                .append("관찰값은 시간 / 리본 높이 / 리본 색상 표본 수예요. *는 연출 감지예요.");
        for(Attempt a:recent) {
            out.append("\n\n").append(a.number).append(a.mark==Flow.Mark.OPEN?"회차 열기":"회차 보내기");
            if(a.tap<0)out.append(" · × 미시도");else out.append(" · × ").append(a.tap).append(" ms");
            if(a.profile<0)out.append(" · 복귀 미확인");else out.append(" · 복귀 ").append(a.profile).append(" ms");
            out.append("\n관찰 ").append(a.samples).append("회");
            for(int i=0;i<a.samples;i++) {
                out.append("  ").append(a.elapsed[i]).append('/');
                if(a.count[i]==0)out.append('–');else out.append(a.y[i]);
                out.append('/').append(a.count[i]);
                if(a.animation[i])out.append('*');
            }
        }
        return out.toString();
    }
}
