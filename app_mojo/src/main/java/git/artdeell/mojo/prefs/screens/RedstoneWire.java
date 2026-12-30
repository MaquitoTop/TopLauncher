package git.artdeell.mojo.prefs.screens;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.widget.SwitchCompat;
import androidx.recyclerview.widget.RecyclerView;

import git.artdeell.mojo.R;

/** Draws a redstone wire from the text of each switch preference to its lever */
public class RedstoneWire extends RecyclerView.ItemDecoration {
    private final Bitmap mOn, mOff;
    private final Paint mPaint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Rect mRect = new Rect();
    private final float mDensity;

    public RedstoneWire(Context context) {
        mOn = BitmapFactory.decodeResource(context.getResources(), R.drawable.redstone_on);
        mOff = BitmapFactory.decodeResource(context.getResources(), R.drawable.redstone_off);
        mDensity = context.getResources().getDisplayMetrics().density;
    }

    @Override
    public void onDrawOver(@NonNull Canvas canvas, @NonNull RecyclerView parent, @NonNull RecyclerView.State state) {
        for (int i = 0; i < parent.getChildCount(); i++) {
            View row = parent.getChildAt(i);
            SwitchCompat lever = findSwitch(row);
            if (lever == null || !lever.isShown()) continue;

            float start = Math.max(textEnd(parent, row, android.R.id.title),
                    textEnd(parent, row, android.R.id.summary)) + 12 * mDensity;
            mRect.set(0, 0, lever.getWidth(), lever.getHeight());
            parent.offsetDescendantRectToMyCoords(lever, mRect);
            float end = mRect.left + 6 * mDensity;
            if (start >= end) continue;

            Bitmap wire = lever.isChecked() ? mOn : mOff;
            float width = 240 * mDensity;
            float height = width * wire.getHeight() / wire.getWidth();
            // the dust sits near the bottom of the image and lines up with the lever base
            float top = mRect.exactCenterY() + 8 * mDensity - height * 0.765f;

            canvas.save();
            canvas.clipRect(start, top, end, top + height);
            for (float right = end; right > start; right -= width) {
                canvas.drawBitmap(wire, null, new RectF(right - width, top, right, top + height), mPaint);
            }
            canvas.restore();
        }
    }

    private float textEnd(RecyclerView parent, View row, int id) {
        TextView text = row.findViewById(id);
        if (text == null || !text.isShown() || text.getLayout() == null) return 0;
        float widest = 0;
        for (int i = 0; i < text.getLineCount(); i++) {
            widest = Math.max(widest, text.getLayout().getLineRight(i));
        }
        mRect.set(0, 0, text.getWidth(), text.getHeight());
        parent.offsetDescendantRectToMyCoords(text, mRect);
        return mRect.left + text.getCompoundPaddingLeft() + widest;
    }

    private static SwitchCompat findSwitch(View view) {
        if (view instanceof SwitchCompat) return (SwitchCompat) view;
        if (!(view instanceof ViewGroup)) return null;
        ViewGroup group = (ViewGroup) view;
        for (int i = 0; i < group.getChildCount(); i++) {
            SwitchCompat found = findSwitch(group.getChildAt(i));
            if (found != null) return found;
        }
        return null;
    }
}
