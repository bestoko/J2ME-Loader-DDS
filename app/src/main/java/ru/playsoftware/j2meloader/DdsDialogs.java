package ru.playsoftware.j2meloader;

import android.app.Activity;
import android.app.Presentation;
import android.view.View;
import android.view.WindowManager;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.view.ContextThemeWrapper;

/** Attach touch dialogs to the lower window without moving the game or library task. */
public final class DdsDialogs {
	public interface Host {
		Presentation lowerWindow();
	}

	public static AlertDialog.Builder builder(Activity activity) {
		Presentation lower = activity instanceof Host host ? host.lowerWindow() : null;
		if (lower == null || !lower.isShowing() || !lower.getDisplay().isValid())
			return new AlertDialog.Builder(activity);
		View root = lower.getWindow().getDecorView();
		if (root.getWindowToken() == null) return new AlertDialog.Builder(activity);
		ContextThemeWrapper context = new ContextThemeWrapper(lower.getContext(), R.style.AppTheme);
		return new AlertDialog.Builder(context) {
			@Override public AlertDialog create() {
				AlertDialog dialog = super.create();
				WindowManager.LayoutParams params = dialog.getWindow().getAttributes();
				params.type = WindowManager.LayoutParams.TYPE_APPLICATION_ATTACHED_DIALOG;
				params.token = root.getWindowToken();
				dialog.getWindow().setAttributes(params);
				dialog.getWindow().getDecorView().addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
					@Override public void onViewAttachedToWindow(View v) {
						activity.getWindow().addFlags(WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE);
					}
					@Override public void onViewDetachedFromWindow(View v) {
						activity.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE);
					}
				});
				return dialog;
			}
		};
	}

	private DdsDialogs() {}
}
