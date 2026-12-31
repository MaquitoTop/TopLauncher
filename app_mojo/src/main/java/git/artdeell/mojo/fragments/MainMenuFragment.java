package git.artdeell.mojo.fragments;

import static git.artdeell.mojo.Tools.openPath;
import static git.artdeell.mojo.Tools.shareLog;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.kdt.mcgui.ProgressLayout;
import com.kdt.mcgui.mcVersionSpinner;

import git.artdeell.mojo.CustomControlsActivity;
import git.artdeell.mojo.R;

import git.artdeell.mojo.Tools;
import git.artdeell.mojo.contracts.OpenDocumentWithExtension;
import git.artdeell.mojo.extra.ExtraConstants;
import git.artdeell.mojo.extra.ExtraCore;
import git.artdeell.mojo.instances.Instance;
import git.artdeell.mojo.instances.Instances;
import git.artdeell.mojo.utils.FileUtils;

import java.io.File;

public class MainMenuFragment extends Fragment {
    public static final String TAG = "MainMenuFragment";

    private mcVersionSpinner mVersionSpinner;

    private final ActivityResultLauncher<Object> mModInstallerLauncher =
            registerForActivityResult(new OpenDocumentWithExtension("jar"), (data)->{
                if(data != null) Tools.launchModInstaller(requireContext(), data);
            });

    private final ActivityResultLauncher<String> mSkinPicker =
            registerForActivityResult(new androidx.activity.result.contract.ActivityResultContracts.GetContent(), uri -> {
                if(uri == null || getView() == null) return;
                try (java.io.InputStream in = requireContext().getContentResolver().openInputStream(uri)) {
                    android.graphics.Bitmap skin = android.graphics.BitmapFactory.decodeStream(in);
                    if(skin == null || skin.getWidth() != 64 || (skin.getHeight() != 64 && skin.getHeight() != 32)) {
                        Toast.makeText(requireContext(), "Skin PNG 64x64 / 64x32", Toast.LENGTH_LONG).show();
                        return;
                    }
                    try (java.io.OutputStream out = new java.io.FileOutputStream(skinFile())) {
                        skin.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out);
                    }
                    showSkin(getView());
                } catch (java.io.IOException e) {
                    Tools.showError(requireContext(), e);
                }
            });

    public void pickSkin() {
        mSkinPicker.launch("image/png");
    }

    private File skinFile() {
        return new File(requireContext().getFilesDir(), "toplauncher_skin.png");
    }

    private void showSkin(View view) {
        git.artdeell.mojo.SkinView model = view.findViewById(R.id.menu_skin_3d);
        if(model == null || !skinFile().isFile()) return;
        model.setSkin(android.graphics.BitmapFactory.decodeFile(skinFile().getAbsolutePath()));
        model.setVisibility(View.VISIBLE);
        view.findViewById(R.id.menu_skin_image).setVisibility(View.GONE);
    }

    public MainMenuFragment(){
        super(R.layout.fragment_launcher);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        Button mNewsButton = view.findViewById(R.id.news_button);
        Button mDiscordButton = view.findViewById(R.id.social_media_button);
        Button mCustomControlButton = view.findViewById(R.id.custom_control_button);
        Button mInstallJarButton = view.findViewById(R.id.install_jar_button);
        Button mShareLogsButton = view.findViewById(R.id.share_logs_button);
        Button mOpenDirectoryButton = view.findViewById(R.id.open_files_button);

        ImageButton mEditProfileButton = view.findViewById(R.id.edit_profile_button);
        Button mPlayButton = view.findViewById(R.id.play_button);
        mVersionSpinner = view.findViewById(R.id.mc_version_spinner);

        Button mSidebarSettings = view.findViewById(R.id.sidebar_settings);
        if(mSidebarSettings != null) { // only the landscape menu has a sidebar
            mSidebarSettings.setOnClickListener(v -> requireActivity().findViewById(R.id.setting_button).performClick());
            Button[] side = {mCustomControlButton, mInstallJarButton, mShareLogsButton, mOpenDirectoryButton, mSidebarSettings};
            // sizes follow the screen, so the menu keeps the same proportions on any phone
            showSkin(view);
            view.post(() -> {
                int px = android.util.TypedValue.COMPLEX_UNIT_PX;
                for(Button button : side) {
                    boolean settings = button == mSidebarSettings;
                    int height = button.getHeight();
                    button.setTextSize(px, height * (settings ? 0.33f : 0.24f));
                    button.setMaxLines(2);
                    ((com.kdt.mcgui.LauncherMenuButton) button).setIconSize((int) (height * (settings ? 0.85f : 0.62f)));
                    button.setPaddingRelative(height / 8, 0, 0, 0);
                    button.setCompoundDrawablePadding(height / 5);
                }
                mPlayButton.setPadding(0, 0, 0, 0);
                mPlayButton.setTextSize(px, mPlayButton.getHeight() * 0.7f);
            });
        }

        mNewsButton.setOnClickListener(v -> Tools.openURL(requireActivity(), Tools.URL_HOME));
        mDiscordButton.setOnClickListener(v -> Tools.openURL(requireActivity(), getString(R.string.social_media_invite)));
        mCustomControlButton.setOnClickListener(v -> startActivity(new Intent(requireContext(), CustomControlsActivity.class)));
        mInstallJarButton.setOnClickListener(v -> runInstallerWithConfirmation());
        mEditProfileButton.setOnClickListener(v -> mVersionSpinner.openProfileEditor(requireActivity()));

        mPlayButton.setOnClickListener(v -> ExtraCore.setValue(ExtraConstants.LAUNCH_GAME, true));

        mShareLogsButton.setOnClickListener((v) -> shareLog(requireContext()));

        mOpenDirectoryButton.setOnClickListener((v)-> openGameDirectory(v.getContext()));


        mNewsButton.setOnLongClickListener((v)->{
            Tools.swapFragment(requireActivity(), GamepadMapperFragment.class, GamepadMapperFragment.TAG, null);
            return true;
        });
    }

    private void openGameDirectory(Context context) {
        Instance instance = Instances.loadSelectedInstance();
        if(instance == null) {
            Toast.makeText(context, R.string.no_instance, Toast.LENGTH_LONG).show();
            return;
        }
        File gameDirectory = instance.getGameDirectory();
        if(FileUtils.ensureDirectorySilently(gameDirectory)) {
            openPath(context, gameDirectory, false);
        }else {
            Toast.makeText(context, R.string.gamedir_open_failed, Toast.LENGTH_LONG).show();
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        ExtraCore.setValue(ExtraConstants.REFRESH_ACCOUNT_SPINNER, true);
    }

    private void runInstallerWithConfirmation() {
        if(!ProgressLayout.ensureNoOngoingTasks(requireContext())) return;
        mModInstallerLauncher.launch(null);
    }
}
