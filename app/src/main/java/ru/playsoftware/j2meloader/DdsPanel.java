package ru.playsoftware.j2meloader;

import android.app.Activity;
import android.app.Presentation;
import android.content.Context;
import android.graphics.Point;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.hardware.display.DisplayManager;
import android.os.Build;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Display;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.graphics.ColorUtils;

/** Touch controls for the RG DDS 960 x 720 secondary display. */
public final class DdsPanel extends LinearLayout {
	private final int bg, tile, ink, accent, muted, danger;
	private final Activity host;
	private LinearLayout row;
	private final TextView subtitle;

	public static Display lowerDisplay(Activity host) {
		if (!"RG DDS".equalsIgnoreCase(Build.MODEL)
				|| host.getWindowManager().getDefaultDisplay().getDisplayId() != Display.DEFAULT_DISPLAY) return null;
		DisplayManager dm = (DisplayManager) host.getSystemService(Context.DISPLAY_SERVICE);
		for (Display display : dm.getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION)) {
			Point size = new Point();
			display.getRealSize(size);
			if (size.x == 960 && size.y == 720) return display;
		}
		return null;
	}

	public static void prepare(Presentation screen) {
		screen.getWindow().addFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE);
		screen.getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY |
				View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION);
	}

	public DdsPanel(Context context, Activity host, String title, String detail, int theme) {
		super(context);
		this.host = host;
		boolean paper = theme == 1;
		bg = paper ? 0xffede8db : theme == 2 ? 0xff0e1c19 : 0xff101722;
		tile = paper ? 0xfffffcf2 : theme == 2 ? 0xff1a332d : 0xff1d2939;
		ink = paper ? 0xff23342e : 0xfff2f7fc;
		accent = paper ? 0xffa34224 : theme == 2 ? 0xffbce697 : 0xff80e1cc;
		danger = paper ? 0xffa43732 : 0xffffaa9f;
		muted = ColorUtils.blendARGB(tile, ink, .68f);
		setOrientation(VERTICAL);
		setPadding(18,14,18,14);
		setBackgroundColor(bg);
		LinearLayout head = new LinearLayout(context);
		head.setGravity(Gravity.CENTER_VERTICAL);
		head.setPadding(10,0,8,6);
		addView(head,-1,108);
		LinearLayout info = new LinearLayout(context);
		info.setOrientation(VERTICAL);
		info.addView(text(title,37,ink,true));
		subtitle = text(detail,22,muted,false);
		info.addView(subtitle);
		head.addView(info,new LayoutParams(0,-2,1));
		row = head;
	}

	public void detail(String value) { subtitle.setText(value); }

	private TextView text(String title, int size, int color, boolean bold) {
		TextView v = new TextView(getContext());
		v.setText(title);
		v.setSingleLine();
		v.setEllipsize(TextUtils.TruncateAt.END);
		v.setTextColor(color);
		v.setTextSize(TypedValue.COMPLEX_UNIT_PX, size);
		if (bold) v.setTypeface(Typeface.DEFAULT_BOLD);
		return v;
	}

	private GradientDrawable rounded(int color, int border) {
		GradientDrawable shape = new GradientDrawable();
		shape.setCornerRadius(26);
		shape.setColor(color);
		shape.setStroke(2,border);
		return shape;
	}

	private void bind(LinearLayout v, int fill, Runnable click) {
		StateListDrawable states = new StateListDrawable();
		states.addState(new int[]{android.R.attr.state_pressed},rounded(ColorUtils.blendARGB(fill,ink,.16f),accent));
		states.addState(new int[]{},rounded(fill,ColorUtils.blendARGB(fill,ink,.08f)));
		v.setBackground(states);
		if (click == null) {
			v.setAlpha(.45f);
			v.setEnabled(false);
			return;
		}
		v.setOnClickListener(view -> {
			if (!host.isFinishing() && !host.isDestroyed() && host.hasWindowFocus()) click.run();
		});
	}

	private ImageView icon(int id, int color) {
		ImageView v = new ImageView(getContext());
		v.setImageResource(id);
		v.setColorFilter(color);
		return v;
	}

	public void headerAction(int id, String label, boolean exit, Runnable click) {
		LinearLayout action = new LinearLayout(getContext());
		action.setGravity(Gravity.CENTER);
		int color = exit ? danger : accent;
		action.addView(icon(id,color),34,34);
		TextView caption = text(label,25,color,true);
		caption.setPadding(13,0,0,0);
		action.addView(caption);
		bind(action,ColorUtils.blendARGB(bg,color,.12f),click);
		row.addView(action,210,76);
	}

	public void line(float weight) {
		row = new LinearLayout(getContext());
		row.setBaselineAligned(false);
		addView(row,new LayoutParams(-1,0,weight));
	}

	public void item(int icon, String title, Runnable click) {
		card(icon,title,null,1,false,click);
	}

	public void card(int id, String title, String hint, float weight, boolean primary, Runnable click) {
		LinearLayout c = new LinearLayout(getContext());
		c.setOrientation(VERTICAL);
		c.setGravity(Gravity.CENTER);
		c.setPadding(10,6,10,6);
		int fg = primary ? bg : ink;
		int size = hint == null ? 47 : 53;
		ImageView image = icon(id,primary ? fg : accent);
		// These two upstream vectors include padding inside their viewport.
		if (id == R.drawable.ic_setting_theme || id == R.drawable.ic_setting_backup) {
			image.setScaleX(1.55f);
			image.setScaleY(1.55f);
		}
		c.addView(image,size,size);
		TextView caption = text(title, hint == null ? 27 : 30,fg,true);
		caption.setGravity(Gravity.CENTER);
		caption.setPadding(0,12,0,0);
		c.addView(caption);
		if (hint != null) {
			TextView note = text(hint,22,primary ? bg : muted,false);
			note.setGravity(Gravity.CENTER);
			c.addView(note);
		}
		bind(c,primary ? accent : tile,click);
		LayoutParams lp = new LayoutParams(0,-1,weight);
		lp.setMargins(8,8,8,8);
		row.addView(c,lp);
	}
}
