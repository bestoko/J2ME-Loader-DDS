/*
 * Copyright 2017 Nikita Shakarun
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package ru.playsoftware.j2meloader.info;

import android.app.Dialog;
import android.os.Bundle;
import android.text.Html;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.DialogFragment;
import ru.playsoftware.j2meloader.R;

public class AboutDialogFragment extends DialogFragment {
	@NonNull
	@Override
	public Dialog onCreateDialog(Bundle savedInstanceState) {
		TextView tv = new TextView(requireContext());
		tv.setText(Html.fromHtml("<a href='https://github.com/bestoko/J2ME-Loader-DDS'>本仓库 · J2ME Loader DDS</a>"
				+ "<br><br><a href='https://github.com/nikita36078/J2ME-Loader'>原仓库 · J2ME Loader</a>"));
		tv.setTextSize(17);
		tv.setMovementMethod(android.text.method.LinkMovementMethod.getInstance());
		int padding = (int)(24 * getResources().getDisplayMetrics().density);
		tv.setPadding(padding,padding,padding,padding);
		return ru.playsoftware.j2meloader.DdsDialogs.builder(requireActivity()).setTitle(R.string.app_name)
				.setView(tv).setPositiveButton(R.string.close, null).create();
	}
}
