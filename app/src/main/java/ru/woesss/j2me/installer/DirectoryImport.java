package ru.woesss.j2me.installer;

import android.content.Context;
import android.net.Uri;
import android.util.Log;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import ru.playsoftware.j2meloader.applist.AppItem;
import ru.playsoftware.j2meloader.appsdb.AppRepository;
import ru.playsoftware.j2meloader.config.Config;
import ru.playsoftware.j2meloader.util.FileUtils;
import ru.playsoftware.j2meloader.util.ZipUtils;
import ru.woesss.j2me.jar.Descriptor;

/** Stage independent JARs in parallel. Commit in source order so duplicate resolution is stable. */
final class DirectoryImport {
	interface Progress { void update(int done, int added, int skipped, int failed); }
	private static final String TAG = "DdsImport";
	private static final int CHUNK = 48;
	private final Context context;
	private final AppRepository db;
	private final File library = new File(Config.getAppDir());
	private final List<Uri> files;
	private final Map<Uri,String> names;
	private final Progress progress;
	private final Set<String> seen = new HashSet<>();
	final List<String> failures = new ArrayList<>();
	volatile boolean stop;
	int done, added, skipped;
	String reason;

	DirectoryImport(Context context, AppRepository db, List<Uri> files, Map<Uri,String> names, Progress progress) {
		this.context = context;
		this.db = db;
		this.files = new ArrayList<>(files);
		this.names = names;
		this.progress = progress;
	}

	private static final class Entry {
		final File dir;
		final Descriptor descriptor;
		Entry(File dir, Descriptor descriptor) {
			this.dir = dir;
			this.descriptor = descriptor;
		}
	}

	private Entry stage(File dir, Uri uri) throws IOException {
		if (stop) return null;
		if (!dir.mkdir()) throw new IOException("Cannot create staging directory");
		File jar = new File(dir, Config.MIDLET_RES_FILE);
		try (InputStream in = context.getContentResolver().openInputStream(uri);
			 FileOutputStream out = new FileOutputStream(jar)) {
			if (in == null) throw new IOException("Unreadable JAR");
			byte[] buffer = new byte[65536];
			int n;
			while ((n = in.read(buffer)) != -1) out.write(buffer, 0, n);
		}
		Descriptor d = AppInstaller.loadManifest(jar);
		if (d.getName() == null || d.getName().trim().isEmpty()) throw new IOException("Missing MIDlet name");
		if (db.get(d.getName(), d.getVendor()) != null) return null;
		File icon = new File(dir, Config.MIDLET_ICON_FILE);
		if (d.getIcon() != null) {
			try {
				ZipUtils.unzipEntry(jar, d.getIcon(), icon);
			} catch (IOException e) {
				icon.delete();
			}
		}
		d.writeTo(new File(dir, Config.MIDLET_MANIFEST_FILE));
		return new Entry(dir, d);
	}

	private AppItem commit(Entry entry) throws IOException {
		Descriptor d = entry.descriptor;
		String key = d.getName() + "\u0000" + d.getVendor();
		if (seen.contains(key)) return null;
		String name = d.getName().replaceAll(FileUtils.ILLEGAL_FILENAME_CHARS, "").trim();
		if (name.isEmpty() || name.equals(".") || name.equals("..") || name.equals(".tmp")) name = "MIDlet";
		File target = new File(library, name);
		for (int i = 1; target.exists(); i++) target = new File(library, name + "_" + i);
		if (!entry.dir.renameTo(target)) throw new IOException("Cannot commit JAR");
		seen.add(key);
		AppItem app = new AppItem(target.getName(), d.getName(), d.getVendor(), d.getVersion());
		if (new File(target, Config.MIDLET_ICON_FILE).isFile()) app.setImagePathExt(Config.MIDLET_ICON_FILE);
		return app;
	}

	void run() throws Exception {
		long start = android.os.SystemClock.elapsedRealtime();
		File work = new File(library.getParentFile(), ".dds-import-" + java.util.UUID.randomUUID());
		if (!work.mkdir()) throw new IOException("Cannot create import workspace");
		ExecutorService pool = Executors.newFixedThreadPool(3);
		try {
			while (done < files.size() && !stop) {
				if (library.getUsableSpace() < 256L * 1024 * 1024) {
					reason = "可用空间不足";
					stop = true;
					break;
				}
				int first = done;
				int end = Math.min(first + CHUNK, files.size());
				List<Future<Entry>> jobs = new ArrayList<>();
				List<AppItem> batch = new ArrayList<>();
				for (int i = first; i < end; i++) {
					Uri uri = files.get(i);
					File dir = new File(work, Integer.toString(i));
					jobs.add(pool.submit(() -> stage(dir, uri)));
				}
				for (Future<Entry> job : jobs) {
					Uri uri = files.get(done);
					try {
						Entry entry = job.get();
						if (entry == null && stop) break;
						AppItem item = entry == null ? null : commit(entry);
						if (item == null) skipped++;
						else batch.add(item);
					} catch (java.util.concurrent.ExecutionException | IOException e) {
						Log.w(TAG, "Import failed: " + names.get(uri), e);
						failures.add(names.get(uri));
					}
					FileUtils.deleteDirectory(new File(work,Integer.toString(done)));
					done++;
					if (stop) break;
				}
				if (!batch.isEmpty()) db.insertImported(batch);
				added += batch.size();
				progress.update(done, added, skipped, failures.size());
			}
		} finally {
			pool.shutdownNow();
			if (pool.awaitTermination(20, TimeUnit.SECONDS)) FileUtils.deleteDirectory(work);
			Log.i(TAG, "processed=" + done + " added=" + added + " skipped=" + skipped +
					" failed=" + failures.size() + " ms=" + (android.os.SystemClock.elapsedRealtime() - start));
		}
	}
}
