package kr.krono.shelf;

import android.content.Context;
import android.util.AttributeSet;
import android.widget.LinearLayout;

/**
 * 넓은 화면(Krono 439dp 폭 및 PC 창)에서도 콘텐츠가 좌우로 과도하게 퍼지지 않도록
 * 최대 폭(420dp)으로 제한하고 중앙에 배치하는 컨테이너입니다.
 */
public class BoundedLinearLayout extends LinearLayout {

    private static final int MAX_WIDTH_DP = 420;
    private final int maxWidthPx;

    public BoundedLinearLayout(Context context) {
        this(context, null);
    }

    public BoundedLinearLayout(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public BoundedLinearLayout(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        float density = context.getResources().getDisplayMetrics().density;
        this.maxWidthPx = Math.round(MAX_WIDTH_DP * density);
    }

    public int getMaxWidthPx() {
        return maxWidthPx;
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int measuredWidth = MeasureSpec.getSize(widthMeasureSpec);
        if (maxWidthPx > 0 && measuredWidth > maxWidthPx) {
            int mode = MeasureSpec.getMode(widthMeasureSpec);
            widthMeasureSpec = MeasureSpec.makeMeasureSpec(maxWidthPx, mode);
        }
        super.onMeasure(widthMeasureSpec, heightMeasureSpec);
    }
}

