package ru.playsoftware.j2meloader;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.os.ResultReceiver;

// Starting DocumentsUI in the library task moves the entire library to display 2.
// Keep the picker in an independent task and relay only its result.
public final class LowerPickerActivity extends Activity {
	@Override protected void onCreate(Bundle state) {
		super.onCreate(state);
		if (state != null) return;
		Intent picker = getIntent().getParcelableExtra("picker");
		try {
			startActivityForResult(picker, 1);
		} catch (android.content.ActivityNotFoundException | SecurityException e) {
			onActivityResult(1, RESULT_CANCELED, null);
		}
	}

	@Override protected void onActivityResult(int request, int code, Intent data) {
		super.onActivityResult(request, code, data);
		ResultReceiver reply = getIntent().getParcelableExtra("reply");
		Bundle result = new Bundle();
		result.putParcelable("data", data);
		reply.send(code,result);
		finishAndRemoveTask();
	}
}
