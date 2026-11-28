package kr.krono.shelf;

import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

final class ReadingCalendar {
    private final Map<LocalDate,TextView> dates = new HashMap<>();

    ReadingCalendar(ShelfActivity activity, LocalDate today, Set<String> days) {
        LinearLayout calendar = activity.findViewById(R.id.reading_calendar);
        TextView month = activity.text(today.getYear()+"년 "+today.getMonthValue()+"월",19,true);
        TextView legend = activity.text("● 읽은 날",13,false);
        LinearLayout header = new LinearLayout(activity) {
            @Override protected void onMeasure(int widthSpec,int heightSpec) {
                float halfColumn = MeasureSpec.getSize(widthSpec)/14f;
                int left = Math.round(halfColumn-month.getPaint().measureText(month.getText(),0,1)/2);
                int right = Math.round(halfColumn-legend.getPaint().measureText("날")/2);
                setPadding(left,0,right,0);
                super.onMeasure(widthSpec,heightSpec);
            }
        };
        header.setGravity(Gravity.CENTER_VERTICAL);
        calendar.addView(header,-1,activity.dp(40));
        header.addView(month,new LinearLayout.LayoutParams(0,-2,1));
        header.addView(legend);
        LinearLayout week = new LinearLayout(activity);
        calendar.addView(week,-1,activity.dp(26));
        for (String name : new String[]{"일","월","화","수","목","금","토"}) {
            TextView day = activity.text(name,13,false);
            day.setGravity(Gravity.CENTER);
            week.addView(day,new LinearLayout.LayoutParams(0,-1,1));
        }
        LocalDate first = today.withDayOfMonth(1);
        int offset = first.getDayOfWeek().getValue()%7;
        for (int i=0; i<(offset+first.lengthOfMonth()+6)/7; i++) {
            LinearLayout row = new LinearLayout(activity);
            calendar.addView(row,-1,activity.dp(34));
            for (int j=0; j<7; j++) {
                FrameLayout cell = new FrameLayout(activity);
                row.addView(cell,new LinearLayout.LayoutParams(0,-1,1));
                int number = i*7+j-offset+1;
                if (number<1 || number>first.lengthOfMonth()) continue;
                LocalDate date = first.withDayOfMonth(number);
                TextView label = activity.text(String.valueOf(number),16,date.equals(today));
                label.setGravity(Gravity.CENTER);
                cell.addView(label,new FrameLayout.LayoutParams(activity.dp(32),activity.dp(32),Gravity.CENTER));
                dates.put(date,label);
            }
        }
        mark(days);
    }

    void mark(Set<String> days) {
        for (Map.Entry<LocalDate,TextView> entry : dates.entrySet()) {
            LocalDate date = entry.getKey();
            TextView label = entry.getValue();
            android.content.SharedPreferences history=label.getContext().getSharedPreferences("reading_calendar",0);
            String booksKey="books-"+date;
            if ((days.contains(date.toString()) || history.contains(booksKey)) && label.getBackground()==null) {
                GradientDrawable circle = new GradientDrawable();
                circle.setShape(GradientDrawable.OVAL);
                circle.setColor(Color.BLACK);
                label.setBackground(circle);
                label.setTextColor(Color.WHITE);
                label.setTypeface(Typeface.DEFAULT_BOLD);
                ((FrameLayout)label.getParent()).setOnClickListener(v->showBooks(label,date,history));
                label.setContentDescription(date.getMonthValue()+"월 "+date.getDayOfMonth()+"일, 읽은 날");
            }
        }
    }
    private static void showBooks(TextView anchor,LocalDate date,android.content.SharedPreferences history) {
        android.widget.PopupMenu popup=new android.widget.PopupMenu(anchor.getContext(),anchor);
        popup.getMenu().add(date.getMonthValue()+"월 "+date.getDayOfMonth()+"일 읽은 책").setEnabled(false);
        Set<String> books=history.getStringSet("books-"+date,java.util.Collections.emptySet());
        if (books.isEmpty()) popup.getMenu().add("저장된 책 제목이 없습니다");
        else for (String title:new java.util.TreeSet<>(books)) popup.getMenu().add(title);
        popup.show();
    }

}
