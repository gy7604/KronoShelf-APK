package kr.krono.shelf;

import android.content.Context;
import android.graphics.Rect;
import android.text.method.TransformationMethod;
import android.util.AttributeSet;
import android.view.View;
import android.widget.TextView;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Wrap the displayed title while leaving the original text available to taps and edits. */
public final class BookTitleView extends TextView {
    private static final Pattern WORD = Pattern.compile("[^\\s\\p{Z}]+");
    private int textWidth;

    public BookTitleView(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int width = MeasureSpec.getSize(widthSpec) - getCompoundPaddingLeft() - getCompoundPaddingRight();
        if (width > 0 && width != textWidth) {
            textWidth = width;
            setTransformationMethod(new TransformationMethod() {
                @Override public CharSequence getTransformation(CharSequence source, View view) {
                    if (source == null) return "";
                    String title = source.toString();
                    StringBuilder display = new StringBuilder(title);
                    Matcher words = WORD.matcher(title);
                    int lineStart = 0, previousEnd = 0;
                    while (words.find()) {
                        int newline = title.lastIndexOf('\n', words.start());
                        lineStart = Math.max(lineStart, newline + 1);
                        if (previousEnd > lineStart && words.start() > previousEnd
                                && getPaint().measureText(title, lineStart, words.end()) > textWidth) {
                            display.setCharAt(words.start() - 1, '\n');
                            lineStart = words.start();
                        }
                        previousEnd = words.end();
                    }
                    return display.toString();
                }
                @Override public void onFocusChanged(View view, CharSequence source, boolean focused,
                        int direction, Rect previous) {}
            });
        }
        super.onMeasure(widthSpec, heightSpec);
    }
}
