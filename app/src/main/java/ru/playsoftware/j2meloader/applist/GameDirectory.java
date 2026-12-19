package ru.playsoftware.j2meloader.applist;

import android.content.ContentResolver;
import ru.woesss.j2me.installer.BatchInstallerDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.provider.DocumentsContract;
import android.text.Editable;
import android.text.TextWatcher;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;

import java.util.ArrayList;
import java.util.Locale;

final class GameDirectory {
	interface Pick { void accept(Uri uri); }
	private static final String TREE = "library";
	private final Fragment owner;
	private final Pick pick;
	private final ActivityResultLauncher<Uri> chooser;
	private AlertDialog dialog;
	private int generation;

	GameDirectory(Fragment owner, Pick pick) {
		this.owner = owner;
		this.pick = pick;
		chooser = owner.registerForActivityResult(new ActivityResultContracts.OpenDocumentTree(), uri -> {
			if (uri == null) return;
			ContentResolver resolver = owner.requireContext().getContentResolver();
			try {
				resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
			} catch (SecurityException e) {
				Toast.makeText(owner.requireContext(), "目录授权失败，请重新选择", Toast.LENGTH_LONG).show();
				return;
			}
			Uri old = tree();
			prefs().edit().putString(TREE, uri.toString()).apply();
			if (owner instanceof AppsListFragment list) list.refreshControls();
			if (old != null && !old.equals(uri)) {
				try {
					resolver.releasePersistableUriPermission(old, Intent.FLAG_GRANT_READ_URI_PERMISSION);
				} catch (SecurityException ignored) { }
			}
			open();
		});
	}

	private SharedPreferences prefs() {
		return owner.requireContext().getSharedPreferences("game_directory", 0);
	}

	private Uri tree() {
		String value = prefs().getString(TREE, null);
		return value == null ? null : Uri.parse(value);
	}

	String label() {
		Uri root = tree();
		if (root == null) return "选择 JAR 目录";
		String folder = DocumentsContract.getTreeDocumentId(root);
		return folder.substring(folder.indexOf(':') + 1);
	}

	void choose() {
		Uri root = tree();
		if (root != null) root = DocumentsContract.buildDocumentUriUsingTree(root, DocumentsContract.getTreeDocumentId(root));
		chooser.launch(root);
	}

	void close() {
		generation++;
		if (dialog != null) dialog.dismiss();
		dialog = null;
	}

	void open() {
		Uri root = tree();
		if (root == null) {
			choose();
			return;
		}
		close();
		int request = generation;
		ContentResolver resolver = owner.requireContext().getContentResolver();
		String folder = DocumentsContract.getTreeDocumentId(root);
		dialog = ru.playsoftware.j2meloader.DdsDialogs.builder(owner.requireActivity()).setMessage("正在读取 " + folder)
				.setOnCancelListener(d -> generation++).show();
		new Thread(() -> {
			ArrayList<Entry> games = new ArrayList<>();
			try (Cursor c = resolver.query(DocumentsContract.buildChildDocumentsUriUsingTree(root, folder),
					new String[]{DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME},
					null, null, null)) {
				if (c == null) throw new IllegalStateException();
				while (c.moveToNext()) {
					String name = c.getString(1);
					if (name != null && name.toLowerCase(Locale.ROOT).endsWith(".jar"))
						games.add(new Entry(name, DocumentsContract.buildDocumentUriUsingTree(root, c.getString(0))));
				}
				java.util.Collections.sort(games, (x,y) -> x.name.compareToIgnoreCase(y.name));
			} catch (RuntimeException e) {
				new Handler(Looper.getMainLooper()).post(() -> {
					if (generation == request) show(folder, null);
				});
				return;
			}
			new Handler(Looper.getMainLooper()).post(() -> {
				if (generation == request) show(folder, games);
			});
		}, "GameDirectory").start();
	}

	private void show(String folder, ArrayList<Entry> games) {
		close();
		if (games == null || games.isEmpty()) {
			dialog = ru.playsoftware.j2meloader.DdsDialogs.builder(owner.requireActivity())
					.setNeutralButton("更换目录", (d,w) -> choose()).setNegativeButton("关闭", null)
					.setTitle(folder).setMessage(games == null ? "目录无法读取，请检查 SD 卡或重新授权" :
					"目录中没有 JAR 文件，请选择直接存放游戏的文件夹").show();
			return;
		}
		dialog = ru.playsoftware.j2meloader.DdsDialogs.builder(owner.requireActivity())
				.setTitle("导入目录中的全部游戏？")
				.setMessage(folder + "\n\n找到 " + games.size() + " 个 JAR 文件。已安装的游戏将跳过，原文件和存档不变。\n\n并行导入，可中途停止。首次启动游戏时会自动转换并缓存。")
				.setPositiveButton("全部导入", (d,w) -> {
					java.util.LinkedHashMap<Uri,String> sources = new java.util.LinkedHashMap<>();
					for (Entry game : games) sources.put(game.uri, game.name);
					BatchInstallerDialog.fromDirectory(sources).show(owner.getParentFragmentManager(), "installer");
				})
				.setNeutralButton("挑选游戏", (d,w) -> browse(folder, games))
				.setNegativeButton("取消", null).show();
	}

	private void browse(String folder, ArrayList<Entry> games) {
		AlertDialog.Builder builder = ru.playsoftware.j2meloader.DdsDialogs.builder(owner.requireActivity())
				.setNeutralButton("更换目录", (d,w) -> choose()).setNegativeButton("关闭", null);
		EditText search = new EditText(owner.requireContext());
		search.setHint("搜索 " + games.size() + " 个游戏 · " + folder);
		search.setSingleLine();
		ArrayAdapter<Entry> adapter = new ArrayAdapter<>(owner.requireContext(), android.R.layout.simple_list_item_1,
				new ArrayList<>(games));
		search.addTextChangedListener(new TextWatcher() {
			public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
			public void onTextChanged(CharSequence s, int start, int before, int count) {}
			public void afterTextChanged(Editable s) {
				String q = s.toString().trim().toLowerCase(Locale.ROOT);
				adapter.setNotifyOnChange(false);
				adapter.clear();
				for (Entry entry : games) if (entry.name.toLowerCase(Locale.ROOT).contains(q)) adapter.add(entry);
				adapter.notifyDataSetChanged();
			}
		});
		dialog = builder.setCustomTitle(search).setAdapter(adapter, (d,i) -> pick.accept(adapter.getItem(i).uri)).show();
	}

	private static final class Entry {
		final String name;
		final Uri uri;
		Entry(String name, Uri uri) { this.name = name; this.uri = uri; }
		@Override public String toString() { return name; }
	}
}
