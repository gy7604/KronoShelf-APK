package kr.krono.shelf;

import android.content.Context;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
import android.widget.FrameLayout;

public class BookCard extends FrameLayout {
    Runnable edit;
    private float downX,downY;
    private boolean tracking;
    private final Runnable hold=()->{
        if (tracking && edit!=null) {
            tracking=false;
            edit.run();
        }
    };

    public BookCard(Context context, AttributeSet attrs) { super(context,attrs); }

    @Override public boolean dispatchTouchEvent(MotionEvent event) {
        switch(event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX=event.getX(); downY=event.getY(); tracking=true;
                postDelayed(hold,3000);
                return true;
            case MotionEvent.ACTION_MOVE:
                if (Math.hypot(event.getX()-downX,event.getY()-downY)<=ViewConfiguration.get(getContext()).getScaledTouchSlop()) return true;
                break;
            case MotionEvent.ACTION_UP:
                removeCallbacks(hold);
                if (tracking) {
                    tracking=false;
                    // Dispatch the tap only after ruling out a three-second hold.
                    MotionEvent down=MotionEvent.obtain(event);
                    down.setAction(MotionEvent.ACTION_DOWN);
                    super.dispatchTouchEvent(down);
                    down.recycle();
                    super.dispatchTouchEvent(event);
                }
                return true;
            default: break;
        }
        tracking=false;
        removeCallbacks(hold);
        return true;
    }

    @Override protected void onDetachedFromWindow() {
        tracking=false;
        removeCallbacks(hold);
        super.onDetachedFromWindow();
    }
}
