package kr.krono.shelf;

import android.graphics.Bitmap;
import android.graphics.Rect;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.*;
import com.google.mlkit.vision.text.korean.KoreanTextRecognizerOptions;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

final class CoverTitle {
    interface Callback { void complete(String title, String author); }

    static void read(Bitmap cover, Callback callback) {
        TextRecognizer recognizer=TextRecognition.getClient(new KoreanTextRecognizerOptions.Builder().build());
        try {
            // Very small lettering on a widget thumbnail benefits from a larger input raster.
            float scale=Math.min(4f,960f/Math.max(cover.getWidth(),cover.getHeight()));
            Bitmap bitmap=Bitmap.createScaledBitmap(cover,Math.max(1,Math.round(cover.getWidth()*scale)),
                Math.max(1,Math.round(cover.getHeight()*scale)),true);
            if(bitmap.getConfig()==Bitmap.Config.HARDWARE) bitmap=bitmap.copy(Bitmap.Config.ARGB_8888,false);
            recognizer.process(InputImage.fromBitmap(bitmap,0)).addOnCompleteListener(task->{
                try {if (task.isSuccessful()) callback.complete(pick(task.getResult()),author(task.getResult())); else callback.complete("","");}
                finally {recognizer.close();}
            });
        } catch(RuntimeException e) {recognizer.close(); callback.complete("","");}
    }

    private static String author(Text result) {
        java.util.regex.Pattern credit=java.util.regex.Pattern.compile("^([가-힣A-Za-z·. ]{2,28}?) *지음(?:$|[ |·/].*)");
        for (Text.TextBlock block:result.getTextBlocks()) for (Text.Line line:block.getLines()) {
            java.util.regex.Matcher match=credit.matcher(line.getText().trim());
            if (match.matches()) return match.group(1).trim();
        }
        return "";
    }

    private static float typeSize(Text.Line line) {
        Rect box=line.getBoundingBox();
        if(box==null) return 0;
        String compact=line.getText().replaceAll("\\s+","");
        if(compact.isEmpty()) return 0;
        float advance=box.width()/(float)compact.codePointCount(0,compact.length());
        // Sparse or partially recognized small print can have an inflated line width.
        return (float)Math.sqrt(Math.min(advance,box.height())*box.height())
            * Math.min(1f,box.height()/Math.max(1f,advance));
    }

    private static String pick(Text result) {
        List<Text.Line> lines=new ArrayList<>();
        float largest=0;
        for(Text.TextBlock block:result.getTextBlocks()) for(Text.Line line:block.getLines()) {
            if(line.getBoundingBox()==null || !line.getText().matches(".*[\\p{L}\\p{N}].*")) continue;
            lines.add(line);
            largest=Math.max(largest,typeSize(line));
        }
        final float threshold=largest*.76f;
        lines.removeIf(line->typeSize(line)<threshold);
        lines.sort(Comparator.comparingInt((Text.Line line)->line.getBoundingBox().top)
            .thenComparingInt(line->line.getBoundingBox().left));
        StringBuilder title=new StringBuilder();
        for(Text.Line line:lines) {
            if(title.length()>0) title.append(' ');
            title.append(line.getText().trim());
            if(title.length()>180) break;
        }
        return title.toString();
    }
}


