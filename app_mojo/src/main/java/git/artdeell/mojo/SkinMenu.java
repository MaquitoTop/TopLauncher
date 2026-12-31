package git.artdeell.mojo;

import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.drawable.BitmapDrawable;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.ScrollView;
import android.widget.TextView;

import org.apache.commons.io.IOUtils;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.util.Arrays;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import git.artdeell.mojo.authenticator.AuthType;
import git.artdeell.mojo.authenticator.accounts.Account;
import git.artdeell.mojo.authenticator.accounts.Accounts;
import git.artdeell.mojo.prefs.LauncherPreferences;

/** The Play and Skins pages of the landscape menu */
public class SkinMenu {
    private static final String BUILT_IN = "builtin:";
    private static final String SELECTED = "toplauncher_selected_skin";
    private final View mRoot;
    private final Context mContext;
    private final SkinView mModel;
    private final TextView mListButton;
    private int mRequest;

    public SkinMenu(View root) {
        mRoot = root;
        mContext = root.getContext();
        mModel = root.findViewById(R.id.menu_skin_3d);
        mListButton = root.findViewById(R.id.skin_list_button);
        mListButton.setOnClickListener(v -> showList());
    }

    public void showTab(boolean skins) {
        int play = skins ? View.GONE : View.VISIBLE;
        int other = skins ? View.VISIBLE : View.GONE;
        for(int id : new int[]{R.id.play_frame, R.id.mc_version_spinner, R.id.edit_profile_button}) {
            mRoot.findViewById(id).setVisibility(play);
        }
        mRoot.findViewById(R.id.add_skin_frame).setVisibility(other);
        mListButton.setVisibility(other);
        refresh();
    }

    public void add(Bitmap skin) throws IOException {
        File file = new File(folder(), "skin_" + System.currentTimeMillis() + ".png");
        save(skin, file);
        select(file.getName());
    }

    /** The skin chosen in the list, otherwise the account skin, or Steve when offline. */
    public void refresh() {
        int request = ++mRequest;
        String chosen = LauncherPreferences.DEFAULT_PREF.getString(SELECTED, "");
        File file = new File(folder(), chosen);
        mListButton.setText(R.string.skins_list);
        setListFace(null);
        if(!chosen.startsWith(BUILT_IN) && !chosen.isEmpty() && file.isFile()) {
            Bitmap skin = BitmapFactory.decodeFile(file.getAbsolutePath());
            if(skin != null) {
                mModel.setSkin(skin);
                setListFace(skin);
                return;
            }
        }
        MojoApplication.sExecutorService.execute(() -> {
            Bitmap skin = chosen.startsWith(BUILT_IN) ? builtIn(chosen.substring(BUILT_IN.length())) : accountSkin();
            if(skin == null) skin = builtIn("steve");
            Bitmap result = skin;
            Tools.runOnUiThread(() -> {
                if(request != mRequest) return; // something newer was asked meanwhile
                mModel.setSkin(result);
                setListFace(result);
            });
        });
    }

    private void setListFace(Bitmap skin) {
        int size = (int) (32 * mContext.getResources().getDisplayMetrics().density);
        BitmapDrawable face = skin == null ? null : face(skin, size);
        mListButton.setCompoundDrawables(face, null,
                mContext.getDrawable(R.drawable.spinner_arrow), null);
        if(mListButton.getCompoundDrawables()[2] != null) {
            mListButton.getCompoundDrawables()[2].setBounds(0, 0, size / 3, size / 3);
        }
    }

    private BitmapDrawable face(Bitmap skin, int size) {
        int unit = skin.getWidth() / 8;
        Bitmap head = Bitmap.createScaledBitmap(Bitmap.createBitmap(skin, unit, unit, unit, unit), size, size, false);
        BitmapDrawable drawable = new BitmapDrawable(mContext.getResources(), head);
        drawable.setBounds(0, 0, size, size);
        return drawable;
    }

    private File folder() {
        File folder = new File(mContext.getFilesDir(), "toplauncher_skins");
        if(!folder.isDirectory() && !folder.mkdirs()) Log.w("SkinMenu", "Could not create the skin folder");
        return folder;
    }

    private void select(String name) {
        LauncherPreferences.DEFAULT_PREF.edit().putString(SELECTED, name).apply();
        refresh();
    }

    private void showList() {
        int dp = (int) mContext.getResources().getDisplayMetrics().density;
        LinearLayout list = new LinearLayout(mContext);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setBackgroundColor(Color.rgb(50, 50, 50));
        ScrollView scroll = new ScrollView(mContext);
        scroll.addView(list);
        scroll.setBackgroundColor(Color.rgb(50, 50, 50)); // fills the whole box, even with few skins
        PopupWindow popup = new PopupWindow(scroll, 260 * dp, 180 * dp, true);

        TextView account = row(mContext.getString(R.string.skins_account), dp);
        account.setOnClickListener(v -> {
            popup.dismiss();
            select("");
        });
        list.addView(account);

        // always available, so they have no delete button
        for(String name : new String[]{"Steve", "Alex"}) {
            TextView builtInRow = row(name, dp);
            builtInRow.setOnClickListener(v -> {
                popup.dismiss();
                select(BUILT_IN + name.toLowerCase(java.util.Locale.ROOT));
            });
            list.addView(builtInRow);
        }

        File[] files = folder().listFiles();
        if(files != null) {
            Arrays.sort(files);
            int number = 1;
            for(File file : files) {
                Bitmap skin = BitmapFactory.decodeFile(file.getAbsolutePath());
                if(skin == null) continue;
                LinearLayout line = new LinearLayout(mContext);
                TextView name = row("Skin " + number++, dp);
                name.setCompoundDrawables(face(skin, 32 * dp), null, null, null);
                name.setOnClickListener(v -> {
                    popup.dismiss();
                    select(file.getName());
                });
                ImageView delete = new ImageView(mContext);
                delete.setImageResource(R.drawable.ic_px_trash);
                delete.setPadding(10 * dp, 10 * dp, 10 * dp, 10 * dp);
                delete.setOnClickListener(v -> new AlertDialog.Builder(mContext)
                        .setMessage(R.string.skins_delete)
                        .setNegativeButton(android.R.string.cancel, null)
                        .setPositiveButton(android.R.string.ok, (d, w) -> {
                            if(!file.delete()) Log.w("SkinMenu", "Could not delete the skin");
                            popup.dismiss();
                            refresh();
                        }).show());
                line.addView(name, new LinearLayout.LayoutParams(0, 48 * dp, 1));
                line.addView(delete, new LinearLayout.LayoutParams(48 * dp, 48 * dp));
                list.addView(line);
            }
        }
        popup.showAsDropDown(mListButton, 0, -(mListButton.getHeight() + 180 * dp), Gravity.START);
    }

    private TextView row(String text, int dp) {
        TextView view = new TextView(mContext);
        view.setText(text);
        view.setTextColor(Color.WHITE);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        view.setGravity(Gravity.CENTER_VERTICAL);
        view.setPadding(12 * dp, 0, 12 * dp, 0);
        view.setCompoundDrawablePadding(12 * dp);
        view.setMinHeight(48 * dp);
        return view;
    }

    private static void save(Bitmap skin, File file) throws IOException {
        try (FileOutputStream out = new FileOutputStream(file)) {
            skin.compress(Bitmap.CompressFormat.PNG, 100, out);
        }
    }

    /** @return the skin of a Microsoft or Ely.by account, or null for offline accounts */
    private Bitmap accountSkin() {
        Account account = Accounts.getCurrent();
        if(account == null || account.isLocal()) return null;
        File cache = new File(Tools.DIR_CACHE, "skin-full-" + account.profileId + "-" + account.authType.name() + ".png");
        try {
            // the same address the launcher already uses for the account head
            String address = account.authType.skinUrl == null ? null
                    : String.format(account.authType.skinUrl, account.username);
            if(address != null) {
                byte[] bytes = IOUtils.toByteArray(new URL(address));
                Bitmap skin = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
                if(skin != null && skin.getWidth() >= 64) {
                    save(skin, cache);
                    return skin;
                }
            }
        } catch (Exception e) {
            Log.w("SkinMenu", "Could not download the account skin", e);
        }
        return cache.isFile() ? BitmapFactory.decodeFile(cache.getAbsolutePath()) : null;
    }

    /**
     * Default skins are not shipped in the app. They are read from a downloaded game version,
     * or fetched once from the skin service the launcher already uses.
     */
    private Bitmap builtIn(String name) {
        File[] versions = new File(Tools.DIR_HOME_VERSION).listFiles();
        String folder = name.equals("alex") ? "slim" : "wide";
        if(versions != null) for(File version : versions) {
            File jar = new File(version, version.getName() + ".jar");
            if(!jar.isFile()) continue;
            try (ZipFile zip = new ZipFile(jar)) {
                ZipEntry entry = zip.getEntry("assets/minecraft/textures/entity/player/" + folder + "/" + name + ".png");
                if(entry == null) entry = zip.getEntry("assets/minecraft/textures/entity/" + name + ".png");
                if(entry == null) continue;
                try (InputStream in = zip.getInputStream(entry)) {
                    return BitmapFactory.decodeStream(in);
                }
            } catch (IOException e) {
                Log.w("SkinMenu", "Could not read " + jar, e);
            }
        }
        File cache = new File(Tools.DIR_CACHE, "skin-default-" + name + ".png");
        if(cache.isFile()) return BitmapFactory.decodeFile(cache.getAbsolutePath());
        try {
            String account = name.equals("alex") ? "MHF_Alex" : "MHF_Steve";
            byte[] bytes = IOUtils.toByteArray(new URL(String.format(AuthType.MICROSOFT.skinUrl, account)));
            Bitmap skin = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
            if(skin != null && skin.getWidth() >= 64) {
                save(skin, cache);
                return skin;
            }
        } catch (IOException e) {
            Log.w("SkinMenu", "Could not download the default skin", e);
        }
        return placeholder();
    }

    /** Plain figure used until a game version has been downloaded */
    private static Bitmap placeholder() {
        Bitmap skin = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(skin);
        Paint paint = new Paint();
        paint.setColor(0xFF9A9A9A);
        canvas.drawRect(0, 0, 32, 16, paint); // head
        paint.setColor(0xFF6E6E6E);
        canvas.drawRect(16, 16, 56, 32, paint); // body and right arm
        canvas.drawRect(32, 48, 48, 64, paint); // left arm
        paint.setColor(0xFF4A4A4A);
        canvas.drawRect(0, 16, 16, 32, paint); // legs
        canvas.drawRect(16, 48, 32, 64, paint);
        return skin;
    }
}
