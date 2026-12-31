package git.artdeell.mojo;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Small 3D preview of a player skin. Drag sideways to turn it. */
public class SkinView extends View {
    private Bitmap mSkin;
    private float mYaw = 0.45f, mLastX;
    private final Paint mPaint = new Paint();

    public SkinView(Context context, AttributeSet attrs) {
        super(context, attrs);
        // keep the pixels sharp; newer Android versions smooth bitmaps by default
        mPaint.setFilterBitmap(false);
        mPaint.setAntiAlias(false);
        mPaint.setDither(false);
    }

    public void setSkin(Bitmap skin) {
        mSkin = skin;
        invalidate();
    }

    private static class Face {
        Rect texture;
        float[] points;
        float depth;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if(mSkin == null) return;
        boolean modern = mSkin.getHeight() == mSkin.getWidth();
        List<Face> faces = new ArrayList<>();
        part(faces, 0, 28, 8, 8, 8, 0, 0, 0);
        part(faces, 0, 18, 8, 12, 4, 16, 16, 0);
        // slim skins leave the last columns of the arm empty
        int hd = mSkin.getWidth() / 64;
        int arm = modern && (mSkin.getPixel(55 * hd, 20 * hd) >>> 24) == 0 ? 3 : 4;
        float side = 4 + arm / 2f;
        part(faces, -side, 18, arm, 12, 4, 40, 16, 0);
        part(faces, side, 18, arm, 12, 4, modern ? 32 : 40, modern ? 48 : 16, 0);
        part(faces, -2, 6, 4, 12, 4, 0, 16, 0);
        part(faces, 2, 6, 4, 12, 4, modern ? 16 : 0, modern ? 48 : 16, 0);
        if(modern) { // second layer: hat, jacket, sleeves and trousers
            part(faces, 0, 28, 8, 8, 8, 32, 0, 0.5f);
            part(faces, 0, 18, 8, 12, 4, 16, 32, 0.3f);
            part(faces, -side, 18, arm, 12, 4, 40, 32, 0.3f);
            part(faces, side, 18, arm, 12, 4, 48, 48, 0.3f);
            part(faces, -2, 6, 4, 12, 4, 0, 32, 0.3f);
            part(faces, 2, 6, 4, 12, 4, 0, 48, 0.3f);
        }
        Collections.sort(faces, (a, b) -> Float.compare(a.depth, b.depth));
        Matrix matrix = new Matrix();
        for(Face face : faces) {
            float w = face.texture.width(), h = face.texture.height();
            matrix.setPolyToPoly(new float[]{0, 0, w, 0, 0, h}, 0, face.points, 0, 3);
            canvas.save();
            canvas.concat(matrix);
            canvas.drawBitmap(mSkin, face.texture, new RectF(0, 0, w, h), mPaint);
            canvas.restore();
        }
    }

    private void part(List<Face> faces, float cx, float cy, int w, int h, int d, int u, int v, float grow) {
        float x = w / 2f + grow, y = h / 2f + grow, z = d / 2f + grow;
        face(faces, cx, cy, u + d, v + d, w, h, new float[]{-x, y, z, x, y, z, -x, -y, z});
        face(faces, cx, cy, u + d + w + d, v + d, w, h, new float[]{x, y, -z, -x, y, -z, x, -y, -z});
        face(faces, cx, cy, u, v + d, d, h, new float[]{-x, y, -z, -x, y, z, -x, -y, -z});
        face(faces, cx, cy, u + d + w, v + d, d, h, new float[]{x, y, z, x, y, -z, x, -y, z});
        face(faces, cx, cy, u + d, v, w, d, new float[]{-x, y, -z, x, y, -z, -x, y, z});
    }

    private void face(List<Face> faces, float cx, float cy, int u, int v, int w, int h, float[] corners) {
        float scale = Math.min(getWidth() / 22f, getHeight() / 36f);
        double cos = Math.cos(mYaw), sin = Math.sin(mYaw), pc = Math.cos(0.15), ps = Math.sin(0.15);
        Face face = new Face();
        int hd = mSkin.getWidth() / 64; // Ely.by also serves larger skins
        face.texture = new Rect(u * hd, v * hd, (u + w) * hd, (v + h) * hd);
        face.points = new float[6];
        for(int i = 0; i < 3; i++) {
            double px = corners[i * 3] + cx, py = corners[i * 3 + 1] + cy - 16, pz = corners[i * 3 + 2];
            double rx = px * cos + pz * sin, rz = -px * sin + pz * cos;
            face.points[i * 2] = (float) (getWidth() / 2f + rx * scale);
            face.points[i * 2 + 1] = (float) (getHeight() / 2f - (py * pc - rz * ps) * scale);
            // the average of the two opposite corners is the middle of the face
            if(i > 0) face.depth += (float) (py * ps + rz * pc) / 2;
        }
        float[] p = face.points;
        float cross = (p[2] - p[0]) * (p[5] - p[1]) - (p[3] - p[1]) * (p[4] - p[0]);
        if(cross > 0) faces.add(face); // skip faces turned away
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if(event.getAction() == MotionEvent.ACTION_MOVE) {
            mYaw += (event.getX() - mLastX) * 0.012f;
            invalidate();
        }
        mLastX = event.getX();
        return true;
    }
}
