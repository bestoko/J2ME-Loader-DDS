package ru.playsoftware.j2meloader;

import android.app.Activity;
import android.app.Dialog;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Shared navigation panel for the library and the running game. */
public final class DdsSidebar extends Dialog {
	private final LinearLayout rows;
	private final float density;
	private static final int ACCENT = 0xff90e5d0;
	private static final int MUTED = 0xff9aaabe;

	public DdsSidebar(Activity activity, String section, String title) {
		super(activity, android.R.style.Theme_Material_NoActionBar);
		density = activity.getResources().getDisplayMetrics().density;
		Window w = getWindow();
		w.setGravity(Gravity.LEFT);
		w.setBackgroundDrawable(new ColorDrawable(0xff131d29));
		w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
		w.setDimAmount(.52f);
		w.setWindowAnimations(android.R.style.Animation_Toast);
		setCanceledOnTouchOutside(true);
		ScrollView scroll = new ScrollView(getContext());
		scroll.setFillViewport(true);
		rows = new LinearLayout(getContext());
		rows.setOrientation(LinearLayout.VERTICAL);
		rows.setPadding(dp(12),dp(7),dp(12),dp(7));
		scroll.setOnApplyWindowInsetsListener((view, insets) -> {
			view.setPadding(0, insets.getSystemWindowInsetTop(), 0, insets.getSystemWindowInsetBottom());
			return insets;
		});
		scroll.addView(rows);
		setContentView(scroll);
		TextView eyebrow = label(section, 12, ACCENT);
		eyebrow.setLetterSpacing(.09f);
		rows.addView(eyebrow, -1, dp(22));
		TextView heading = label(title, 21, 0xfff4f8ff);
		heading.setTypeface(Typeface.DEFAULT_BOLD);
		rows.addView(heading, -1, dp(32));
	}

	private int dp(int size) { return Math.round(size * density); }

	private TextView label(String title, int size, int color) {
		TextView text = new TextView(getContext());
		text.setText(title);
		text.setTextColor(color);
		text.setTextSize(size);
		text.setSingleLine();
		text.setEllipsize(TextUtils.TruncateAt.END);
		text.setGravity(Gravity.CENTER_VERTICAL);
		text.setPadding(dp(14),0,dp(12),0);
		return text;
	}

	public void group(String name) {
		View line = new View(getContext());
		line.setBackgroundColor(0xff2b3949);
		LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1,dp(1));
		lp.setMargins(dp(12),dp(4),dp(12),dp(2));
		rows.addView(line,lp);
		rows.addView(label(name,12,MUTED),-1,dp(25));
	}

	private GradientDrawable shape(int color) {
		GradientDrawable shape = new GradientDrawable();
		shape.setCornerRadius(dp(14));
		shape.setColor(color);
		return shape;
	}

	public void item(int icon, String text, Runnable action) {
		TextView row = label(text,16,action == null ? 0xff768595 : 0xffecf2fd);
		Drawable graphic = getContext().getDrawable(icon).mutate();
		graphic.setBounds(0, 0, dp(23), dp(23));
		row.setCompoundDrawables(graphic,null,null,null);
		row.setCompoundDrawablePadding(dp(16));
		row.setCompoundDrawableTintList(ColorStateList.valueOf(action == null ? 0xff637387 : ACCENT));
		StateListDrawable states = new StateListDrawable();
		states.addState(new int[]{android.R.attr.state_pressed},shape(0xff34645f));
		states.addState(new int[]{android.R.attr.state_focused},shape(0xff244745));
		states.addState(new int[]{android.R.attr.state_hovered},shape(0xff233345));
		row.setBackground(states);
		if (action != null) {
			row.setFocusable(true);
			row.setFocusableInTouchMode(false);
			row.setOnClickListener(v -> {
				dismiss();
				action.run();
			});
		} else row.setEnabled(false);
		rows.addView(row,-1,dp(42));
	}

	@Override public boolean dispatchKeyEvent(KeyEvent event) {
		int key = event.getKeyCode();
		if (key == KeyEvent.KEYCODE_BUTTON_B || key == KeyEvent.KEYCODE_MENU) {
			if (event.getAction() == KeyEvent.ACTION_UP) dismiss();
			return true;
		}
		if (key == KeyEvent.KEYCODE_BUTTON_A) {
			if (event.getAction() == KeyEvent.ACTION_UP && getCurrentFocus() != null)
				getCurrentFocus().performClick();
			return true;
		}
		return super.dispatchKeyEvent(event);
	}

	@Override public void show() {
		super.show();
		Window w = getWindow();
		w.setLayout(Math.min(dp(308), (int)(getContext().getResources().getDisplayMetrics().widthPixels * .85)), -1);
		w.getDecorView().setTranslationX(-dp(308));
		w.getDecorView().animate().translationX(0).setDuration(190).start();
	}
}
