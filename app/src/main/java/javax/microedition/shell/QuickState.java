package javax.microedition.shell;

import android.util.AtomicFile;
import android.util.Log;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import java.io.*;
import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.text.DateFormat;
import java.util.*;
import java.util.zip.CheckedInputStream;
import java.util.zip.CheckedOutputStream;
import java.util.zip.CRC32;

import javax.microedition.lcdui.Canvas;
import javax.microedition.lcdui.Display;
import ru.playsoftware.j2meloader.config.Config;

/** A checkpoint of game-owned values, never a serialization of ART or Android objects. */
final class QuickState {
	private static final String TAG = "DdsState";
	private final MicroActivity host;
	private final File dex;
	private final AtomicFile slot;
	private boolean busy;

	QuickState(MicroActivity host, File folder) {
		this.host = host;
		dex = new File(folder, Config.MIDLET_DEX_FILE);
		slot = new AtomicFile(new File(host.getFilesDir(), "states/" +
				UUID.nameUUIDFromBytes(folder.getAbsolutePath().getBytes(java.nio.charset.StandardCharsets.UTF_8)) + ".dds"));
	}

	boolean exists() { return slot.getBaseFile().isFile(); }

	String summary() {
		return exists() ? new java.text.SimpleDateFormat("MM-dd  HH:mm", Locale.CHINA)
				.format(new Date(slot.getBaseFile().lastModified())) : "暂无存档";
	}

	void request(Canvas game, boolean load) {
		if (busy) return;
		if (!exists() && !load) {
			start(game, false);
			return;
		}
		String date = DateFormat.getDateTimeInstance().format(new Date(slot.getBaseFile().lastModified()));
		ru.playsoftware.j2meloader.DdsDialogs.builder(host).setTitle(load ? "读取即时存档" : "覆盖即时存档")
				.setMessage(date + (load ? "\n请先进入存档时的关卡。读档将替换当前进度，部分游戏可能无法恢复。" : "\n替换该游戏上次保存的进度？"))
				.setNegativeButton("取消", null)
				.setPositiveButton(load ? "读档" : "覆盖", (d,w) -> start(game, load)).show();
	}

	private void start(Canvas game, boolean load) {
		if (busy || host.getCurrent() != game) return;
		busy = true;
		game.atNextFrame(() -> {
			String result;
			try {
				if (host.getCurrent() != game) throw new IOException("Canvas changed");
				Values values = new Values(game);
				values.collect(game, MidletThread.runningMidlet());
				if (load) restore(values);
				else save(values);
				result = load ? "已读取即时存档" : "已保存即时存档";
				Log.i(TAG, result + " fields=" + values.slots.size());
			} catch (Exception | LinkageError e) {
				Log.w(TAG, "Checkpoint failed", e);
				result = load ? "无法读档，请进入存档时的同一关卡再试" : "存档失败，原存档保留";
			}
			String message = result;
			host.runOnUiThread(() -> {
				busy = false;
				Toast.makeText(host, message, Toast.LENGTH_LONG).show();
				if (load) game.repaint();
			});
		});
		// Some games only render on input. Fall back to the MIDP event queue.
		host.getWindow().getDecorView().postDelayed(() -> {
			Display display = Display.getDisplay(null);
			if (busy && display != null) display.callSerially(game::runFrameAction);
		}, 600);
	}

	private String version() throws IOException {
		CRC32 crc = new CRC32();
		byte[] buffer = new byte[32768];
		try (InputStream in = new FileInputStream(dex)) {
			int n;
			while ((n = in.read(buffer)) != -1) crc.update(buffer, 0, n);
		}
		return "DDS1/" + crc.getValue();
	}

	private void save(Values values) throws Exception {
		FileOutputStream file = slot.startWrite();
		try {
			CRC32 crc = new CRC32();
			DataOutputStream out = new DataOutputStream(new CheckedOutputStream(new BufferedOutputStream(file), crc));
			out.writeUTF(version());
			out.writeInt(values.slots.size());
			for (Map.Entry<String, Cell> entry : values.slots.entrySet()) {
				out.writeUTF(entry.getKey());
				entry.getValue().write(out);
				if (out.size() > 16 * 1024 * 1024) throw new IOException("State too large");
			}
			out.writeLong(crc.getValue());
			out.flush();
			slot.finishWrite(file);
		} catch (Exception | LinkageError e) {
			slot.failWrite(file);
			throw e;
		}
	}

	private void restore(Values values) throws Exception {
		CRC32 crc = new CRC32();
		List<Cell> changes = new ArrayList<>();
		try (DataInputStream in = new DataInputStream(new CheckedInputStream(new BufferedInputStream(slot.openRead()), crc))) {
			if (!version().equals(in.readUTF())) throw new IOException("Game build changed");
			int count = in.readInt();
			if (count <= 0 || count > 100000) throw new IOException("Invalid state");
			for (int i = 0; i < count; i++) {
				String path = in.readUTF();
				Cell cell = values.slots.get(path);
				if (cell == null) throw new IOException("Missing game object " + path);
				cell.read(in);
				changes.add(cell);
			}
			long expected = crc.getValue();
			if (expected != in.readLong() || in.read() != -1) throw new IOException("Invalid checksum");
		}
		// No live data is changed until the entire snapshot matches this scene.
		int done = 0;
		try {
			for (Cell cell : changes) {
				cell.apply(cell.next);
				done++;
			}
		} catch (Exception e) {
			while (done > 0) {
				Cell cell = changes.get(--done);
				cell.apply(cell.previous);
			}
			throw e;
		}
	}

	private static final class Values {
		final Map<String, Cell> slots = new LinkedHashMap<>();
		final IdentityHashMap<Object, Boolean> visited = new IdentityHashMap<>();
		final Set<Class<?>> statics = new HashSet<>();
		final ArrayDeque<Map.Entry<String,Object>> queue = new ArrayDeque<>();
		final ClassLoader loader;

		Values(Canvas game) { loader = game.getClass().getClassLoader(); }

		void collect(Canvas game, Object midlet) throws Exception {
			if (!(loader instanceof AppClassLoader)) throw new IOException("Unknown loader");
			add("screen", game);
			add("midlet", midlet);
			while (!queue.isEmpty()) {
				Map.Entry<String,Object> entry = queue.remove();
				Object owner = entry.getValue();
				String path = entry.getKey();
				Class<?> type = owner.getClass();
				if (type.isArray()) {
					if (type.getComponentType().isPrimitive()) slots.put(path, new Cell(owner, null));
					else {
						Object[] items = (Object[]) owner;
						for (int i = 0; i < items.length; i++) add(path + "[" + i + "]", items[i]);
					}
				} else if (type == Vector.class) {
					Object[] items = ((Vector<?>)owner).toArray();
					for (int i = 0; i < items.length; i++) add(path + "[" + i + "]", items[i]);
				} else {
					for (Class<?> c = type; c != null && c.getClassLoader() == loader; c = c.getSuperclass()) {
						boolean first = statics.add(c);
						Field[] fields = c.getDeclaredFields();
						Arrays.sort(fields, Comparator.comparing(Field::getName));
						for (Field f : fields) {
							boolean shared = Modifier.isStatic(f.getModifiers());
							if (shared && !first) continue;
							String name = (shared ? "static" : path) + "/" + c.getName() + "." + f.getName();
							f.setAccessible(true);
							if (f.getType().isPrimitive() || f.getType() == String.class) {
								if (!Modifier.isFinal(f.getModifiers())) slots.put(name, new Cell(owner, f));
							} else add(name, f.get(owner));
						}
					}
				}
				if (slots.size() > 100000) throw new IOException("Too many fields");
			}
			if (slots.isEmpty()) throw new IOException("No game state");
		}

		void add(String name, Object value) throws IOException {
			if (value == null) return;
			Class<?> type = value.getClass();
			if (type.getClassLoader() != loader && !type.isArray() && type != Vector.class) return;
			if (visited.put(value, Boolean.TRUE) != null) return;
			if (visited.size() > 40000 || name.length() > 2048) throw new IOException("Game graph too large");
			queue.add(new AbstractMap.SimpleImmutableEntry<>(name, value));
		}
	}

	private static final class Cell {
		final Object target;
		final Field field;
		final Class<?> type;
		Object previous, next;

		Cell(Object target, Field field) {
			this.target = target;
			this.field = field;
			type = field == null ? target.getClass().getComponentType() : field.getType();
		}

		void write(DataOutputStream out) throws Exception {
			out.writeUTF(type.getName());
			if (field != null) {
				writeOne(out, field.get(target));
				return;
			}
			int n = Array.getLength(target);
			out.writeInt(n);
			if (target instanceof byte[] bytes) out.write(bytes);
			else for (int i = 0; i < n; i++) writeOne(out, Array.get(target, i));
		}

		void read(DataInputStream in) throws Exception {
			if (!type.getName().equals(in.readUTF())) throw new IOException("Field type changed");
			if (field != null) {
				previous = field.get(target);
				next = readOne(in);
				return;
			}
			int n = in.readInt();
			if (Array.getLength(target) != n) throw new IOException("Array length changed");
			previous = Array.newInstance(type, n);
			System.arraycopy(target, 0, previous, 0, n);
			next = Array.newInstance(type, n);
			if (next instanceof byte[] bytes) in.readFully(bytes);
			else for (int i = 0; i < n; i++) Array.set(next, i, readOne(in));
		}

		void apply(Object value) throws Exception {
			if (field == null) System.arraycopy(value, 0, target, 0, Array.getLength(target));
			else field.set(target, value);
		}

		void writeOne(DataOutputStream out, Object v) throws IOException {
			if (type == int.class) out.writeInt((Integer)v);
			else if (type == byte.class) out.writeByte((Byte)v);
			else if (type == boolean.class) out.writeBoolean((Boolean)v);
			else if (type == long.class) out.writeLong((Long)v);
			else if (type == short.class) out.writeShort((Short)v);
			else if (type == char.class) out.writeChar((Character)v);
			else if (type == float.class) out.writeFloat((Float)v);
			else if (type == double.class) out.writeDouble((Double)v);
			else {
				out.writeBoolean(v != null);
				if (v != null) out.writeUTF((String)v);
			}
		}

		Object readOne(DataInputStream in) throws IOException {
			if (type == int.class) return in.readInt();
			if (type == byte.class) return in.readByte();
			if (type == boolean.class) return in.readBoolean();
			if (type == long.class) return in.readLong();
			if (type == short.class) return in.readShort();
			if (type == char.class) return in.readChar();
			if (type == float.class) return in.readFloat();
			if (type == double.class) return in.readDouble();
			return in.readBoolean() ? in.readUTF() : null;
		}
	}
}
