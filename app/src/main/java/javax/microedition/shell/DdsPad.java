package javax.microedition.shell;

import android.app.Presentation;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import ru.playsoftware.j2meloader.DdsPanel;
import android.widget.FrameLayout;
import android.os.Bundle;
import android.util.SparseIntArray;
import android.view.Display;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;

import java.util.LinkedHashMap;
import java.util.Map;

import javax.microedition.lcdui.Canvas;
import static javax.microedition.lcdui.Canvas.*;

final class DdsPad extends Presentation {
	private final MicroActivity host;
	private final SharedPreferences prefs;
	private final Map<Integer, Held> held = new LinkedHashMap<>();
	private Board board;
	private FrameLayout pages;
	private DdsPanel tools;
	private static final int MENU = 100, THEME = 101;
	private static final int[][] COLORS = {
		{0xff0e111b, 0xff292f41, 0xff171b29, 0xff49516a, 0xffeff3ff, 0xff77e5db},
		{0xffe8e2d5, 0xfffffcf1, 0xffedeadd, 0xffb6ae99, 0xff273633, 0xffec996e},
		{0xff101f1b, 0xff284639, 0xff192e27, 0xff456454, 0xffd8efbb, 0xffbbe585}
	};
	private static final String[] THEMES = {"夜蓝", "宣纸", "松绿"};
	private int theme;

	static DdsPad open(MicroActivity host) {
		Display display = DdsPanel.lowerDisplay(host);
		if (display == null) return null;
		DdsPad pad = new DdsPad(host, display);
		try {
			pad.show();
			return pad;
		} catch (WindowManager.InvalidDisplayException ignored) {
			return null;
		}
	}

	private DdsPad(MicroActivity host, Display display) {
		super(host, display);
		this.host = host;
		prefs = host.getSharedPreferences("dds", Context.MODE_PRIVATE);
		theme = prefs.getInt("theme", 0);
	}

	@Override protected void onCreate(Bundle state) {
		super.onCreate(state);
		DdsPanel.prepare(this);
		pages = new FrameLayout(getContext());
		board = new Board(getContext());
		pages.addView(board);
		setContentView(pages);
	}

	boolean showingTools() { return tools != null; }

	void keyboard() {
		if (tools == null) return;
		pages.removeView(tools);
		tools = null;
		board.setVisibility(View.VISIBLE);
	}

	DdsPanel tools(String name) {
		releaseTouch();
		tools = new DdsPanel(getContext(), host, name, "游戏工具", theme);
		board.setVisibility(View.GONE);
		pages.addView(tools);
		tools.setAlpha(0f);
		tools.animate().alpha(1f).setDuration(130).start();
		return tools;
	}

	void pausePad() {
		releaseAll();
		hide();
	}

	void resumePad() {
		if (getDisplay().isValid()) show();
	}

	@Override public void onDisplayRemoved() {
		releaseAll();
		super.onDisplayRemoved();
	}

	private final class Held implements Runnable {
		final Canvas target;
		final int key;

		Held(Canvas target, int key) {
			this.target = target;
			this.key = key;
		}

		@Override public void run() {
			if (host.getCurrent() == target && held.get(key) == this) {
				target.postKeyRepeated(key);
				board.postDelayed(this, 85);
			}
		}
	}

	void nextTheme() {
		theme = (theme + 1) % THEMES.length;
		prefs.edit().putInt("theme", theme).apply();
		board.invalidate();
	}

	private void press(int key) {
		if (key == MENU) {
			board.post(() -> {
				if (host.hasWindowFocus() && !showingTools()) host.openOptionsMenu();
			});
		} else if (key == THEME) {
			nextTheme();
		} else if (host.getCurrent() instanceof Canvas game) {
			Held h = new Held(game, key);
			held.put(key, h);
			game.postKeyPressed(key);
			board.postDelayed(h, 410);
		}
	}

	private void release(int key) {
		Held h = held.remove(key);
		if (h != null) {
			board.removeCallbacks(h);
			h.target.postKeyReleased(key);
		}
	}

	void hardware(int source, int key, boolean pressed) {
		if (pressed) board.hardware.put(source, key);
		else board.hardware.delete(source);
		board.invalidate();
	}

	void releaseAll() {
		board.hardware.clear();
		releaseTouch();
	}

	private void releaseTouch() {
		while (!held.isEmpty()) release(held.keySet().iterator().next());
		board.pointers.clear();
		board.invalidate();
	}

	private final class Board extends View {
		private final SparseIntArray hardware = new SparseIntArray();
		private final SparseIntArray pointers = new SparseIntArray();
		private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
		private final RectF box = new RectF();
		private final char[] numbers = "123456789*0#".toCharArray();
		private final String[] letters = {"","ABC","DEF","GHI","JKL","MNO","PQRS","TUV","WXYZ","","",""};
		private final int[] directions = {KEY_UP, KEY_RIGHT, KEY_DOWN, KEY_LEFT};
		private final String[] arrows = {"▲","▶","▼","◀"};

		Board(Context context) {
			super(context);
			p.setTextAlign(Paint.Align.CENTER);
		}

		private int hit(float x, float y) {
			if (y >= 316) {
				int col = (int)((x - 18) / 313), row = (int)((y - 316) / 98);
				if (x < 18 || col >= 3 || row >= 4 || (x-18)%313 > 298 || (y-316)%98 > 86) return 0;
				return numbers[row*3 + col];
			}
			if (x >= 18 && x <= 310 || x >= 650 && x <= 942) {
				if (y >= 18 && y <= 141) return x < 480 ? KEY_SOFT_LEFT : KEY_SOFT_RIGHT;
				if (y >= 155 && y <= 296) {
					if (x < 480) return MENU;
					return x <= 787 ? KEY_CLEAR : x >= 801 ? THEME : 0;
				}
			}
			float dx = x-480, dy = y-157;
			double r = Math.hypot(dx,dy);
			if (r > 144) return 0;
			if (r <= 59) return KEY_FIRE;
			if (Math.abs(dx) > Math.abs(dy)) return dx < 0 ? KEY_LEFT : KEY_RIGHT;
			return dy < 0 ? KEY_UP : KEY_DOWN;
		}

		private void change(int id, int key) {
			int old = pointers.get(id);
			if (old == key) return;
			pointers.delete(id);
			if (pointers.indexOfValue(old) < 0) release(old);
			if (key != 0) {
				boolean first = pointers.indexOfValue(key) < 0;
				pointers.put(id, key);
				if (first) press(key);
			}
			invalidate();
		}

		@Override public boolean onTouchEvent(MotionEvent e) {
			int action = e.getActionMasked();
			if (action == MotionEvent.ACTION_CANCEL) releaseTouch();
			else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_POINTER_UP)
				change(e.getPointerId(e.getActionIndex()), 0);
			else for (int i = 0; i < e.getPointerCount(); i++) {
				int key = hit(e.getX(i)*960/getWidth(), e.getY(i)*720/getHeight());
				if ((key == THEME || key == MENU) && (action == MotionEvent.ACTION_MOVE || i != e.getActionIndex()))
					key = 0;
				change(e.getPointerId(i), key);
			}
			return true;
		}

		private void label(android.graphics.Canvas c, String text, float x, float y, float size, int color) {
			p.setColor(color);
			p.setTextSize(size);
			c.drawText(text, x, y-(p.ascent()+p.descent())/2, p);
		}

		private void button(android.graphics.Canvas c, int key, float x, float y, float w, float h,
				String text, String hint, int size) {
			int[] colors = COLORS[theme];
			boolean active = pointers.indexOfValue(key) >= 0 || hardware.indexOfValue(key) >= 0;
			float radius = (key == 0 || key == KEY_FIRE) ? w/2 : 22;
			box.set(x,y,x+w,y+h);
			p.setColor(colors[3]);
			c.drawRoundRect(box,radius,radius,p);
			box.inset(2,2);
			p.setColor(colors[5]);
			if (!active) p.setShader(new LinearGradient(0,y,0,y+h,colors[1],colors[2],Shader.TileMode.CLAMP));
			c.drawRoundRect(box,radius,radius,p);
			p.setShader(null);
			int ink = active ? 0xff111827 : colors[4];
			label(c,text,x+w/2,y+h/2-(hint.isEmpty()?0:10),size,ink);
			if (!hint.isEmpty()) label(c,hint,x+w/2,y+h/2+22,17,ink);
		}

		@Override protected void onDraw(android.graphics.Canvas c) {
			c.scale(getWidth()/960f,getHeight()/720f);
			int[] colors = COLORS[theme];
			c.drawColor(colors[0]);
			button(c,KEY_SOFT_LEFT,18,18,292,123,"左软键","",32);
			button(c,KEY_SOFT_RIGHT,650,18,292,123,"右软键","",32);
			button(c,MENU,18,155,292,141,"功能页","存档  ·  工具",30);
			button(c,KEY_CLEAR,650,155,137,141,"清除","",30);
			button(c,THEME,801,155,141,141,"主题",THEMES[theme],29);
			button(c,0,338,15,284,284,"","",1);
			for (int i=0;i<4;i++) {
				double a = i*Math.PI/2;
				float x = 480+(float)Math.sin(a)*100, y = 157-(float)Math.cos(a)*100;
				boolean down = pointers.indexOfValue(directions[i]) >= 0 || hardware.indexOfValue(directions[i]) >= 0;
				if (down) {
					p.setColor(colors[5]);
					c.drawCircle(x,y,37,p);
				}
				label(c,arrows[i],x,y,36,down ? 0xff111827 : colors[4]);
			}
			button(c,KEY_FIRE,422,99,116,116,"确定","",28);
			for (int i=0;i<12;i++) button(c,numbers[i],18+313*(i%3),316+98*(i/3),298,86,
					Character.toString(numbers[i]),letters[i],39);
		}
	}
}
