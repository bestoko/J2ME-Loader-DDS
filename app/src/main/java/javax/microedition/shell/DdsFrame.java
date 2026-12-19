package javax.microedition.shell;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.view.View;
import android.view.ViewTreeObserver;

import ru.playsoftware.j2meloader.R;

/** Trim the transparent window out of the 1200 x 720 RetroArch overlay at draw time. */
final class DdsFrame extends View implements ViewTreeObserver.OnPreDrawListener {
	private final javax.microedition.lcdui.Canvas game;
	private final Bitmap art;
	private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
	private final RectF bounds = new RectF();
	private final Rect src = new Rect(), dst = new Rect();
	private int left, right;

	DdsFrame(Context context, javax.microedition.lcdui.Canvas game) {
		super(context);
		this.game = game;
		art = BitmapFactory.decodeResource(getResources(), R.drawable.dds_varcade);
	}

	@Override protected void onAttachedToWindow() {
		super.onAttachedToWindow();
		getViewTreeObserver().addOnPreDrawListener(this);
	}

	@Override protected void onDetachedFromWindow() {
		getViewTreeObserver().removeOnPreDrawListener(this);
		super.onDetachedFromWindow();
	}

	@Override public boolean onPreDraw() {
		game.getVirtualScreenBounds(bounds);
		if (left != (int) bounds.left || right != (int) bounds.right) {
			left = (int) bounds.left;
			right = (int) bounds.right;
			invalidate();
		}
		return true;
	}

	@Override protected void onDraw(Canvas c) {
		if (right <= left) return;
		// Mirror the unbranded panel so both margins stay symmetrical.
		src.set(0, 0, 332, art.getHeight());
		dst.set(0, 0, left, getHeight());
		c.drawBitmap(art, src, dst, paint);
		c.save();
		c.scale(-1, 1, getWidth() / 2f, 0);
		dst.right = getWidth() - right;
		c.drawBitmap(art, src, dst, paint);
		c.restore();
	}
}
