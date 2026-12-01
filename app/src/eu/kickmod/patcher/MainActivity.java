package eu.kickmod.patcher;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

public final class MainActivity extends Activity {
    private static final int PICK = 11, EXPORT = 12, STORAGE = 13;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final ExecutorService updateExecutor = Executors.newSingleThreadExecutor();
    private final AtomicBoolean stopCheck = new AtomicBoolean();
    private SupportProfile support;
    private UpdateClient.Candidate availableUpdate;
    private boolean checkingUpdate;
    private AtomicBoolean cancelled = new AtomicBoolean();
    private boolean busy;
    private volatile boolean closed;
    private StudioLayout layout;
    private Button choose, downloads, cancel, install, export, downloadLink;
    private File result;
    private int activeStep;
    private String cancelTitle = "Cancel patching?", cancelLabel = "Cancel patching";

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        support = SupportProfile.load(this);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN
            | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
        makeUi();
        File previous = new File(getFilesDir(), "output/kick-mod.apk");
        if (supportedOutput(previous)) {
            result = previous; enableOutput();
            layout.toast("Your patched APK from last time is ready in Install");
        }
        incoming(getIntent());
        try {
            String cached = getSharedPreferences("updates", MODE_PRIVATE).getString("candidate", null);
            if (cached != null) setAvailableUpdate(UpdateClient.parse(new org.json.JSONObject(cached)));
        } catch (Exception error) { getSharedPreferences("updates", MODE_PRIVATE).edit().remove("candidate").apply(); }
    }

    @Override protected void onNewIntent(Intent intent) { super.onNewIntent(intent); setIntent(intent); incoming(intent); }
    @Override protected void onResume() {
        super.onResume();
        String message = getSharedPreferences("install", MODE_PRIVATE).getString("result", null);
        if (message != null) {
            getSharedPreferences("install", MODE_PRIVATE).edit().remove("result").apply();
            layout.toast(message.contains("INSTALL_FAILED_ABORTED") ? "Installation cancelled. Nothing was changed." : message);
        }
        checkUpdates(false);
    }

    private void makeUi() {
        layout = new StudioLayout(this, support);
        downloadLink = layout.download; choose = layout.choose; downloads = layout.downloads;
        install = layout.install; export = layout.save; cancel = layout.cancel;
        layout.select = section -> { if (!busy) showContext(section == 0 ? 0 : section == 1 ? 1 : 3); };
        downloadLink.setOnClickListener(v -> openDownload());
        choose.setOnClickListener(v -> pick()); downloads.setOnClickListener(v -> downloads());
        install.setOnClickListener(v -> install()); export.setOnClickListener(v -> export());
        layout.haveFile.setOnClickListener(v -> { showContext(1); choose.requestFocus(); });
        layout.goPatch.setOnClickListener(v -> { showContext(1); choose.requestFocus(); });
        layout.updates.setOnClickListener(v -> openUpdates());
        cancel.setOnClickListener(v -> confirmCancel());
        setContentView(layout.root); downloadLink.requestFocus();
    }
    private void showContext(int index) { activeStep = index; layout.present(index, result); }
    private void setInputs(boolean enabled) { Ui.enable(downloadLink, enabled); Ui.enable(choose, enabled); Ui.enable(downloads, enabled); }
    private void setOutputs(boolean enabled) { Ui.enable(install, enabled); Ui.enable(export, enabled); }
    private void openDownload() {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(support.downloadUrl)));
            layout.toast("Opening APKMirror in your browser…");
        } catch (ActivityNotFoundException error) {
            show("A web browser is needed", "Open APKMirror on another device and select Kick Android TV " + support.version + " (" + support.versionCode + "), arm64-v8a + armeabi-v7a, 320dpi, Android 8.0+. Copy the APKM to this TV's Download folder.");
        }
    }
    private void incoming(Intent intent) {
        Uri uri = null;
        if (Intent.ACTION_VIEW.equals(intent.getAction())) uri = intent.getData();
        if (Intent.ACTION_SEND.equals(intent.getAction())) uri = intent.getParcelableExtra(Intent.EXTRA_STREAM);
        if (uri != null) start(uri);
    }
    private void pick() {
        if (launchPicker(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE), PICK)) return;
        if (launchPicker(new Intent(Intent.ACTION_GET_CONTENT).setType("application/octet-stream").addCategory(Intent.CATEGORY_OPENABLE), PICK)) return;
        if (Build.VERSION.SDK_INT <= 29) downloads();
        else show("File picker unavailable", "Open the original APKM with this patcher from a file manager that grants access to the file.");
    }
    private boolean launchPicker(Intent intent, int request) {
        List<ResolveInfo> handlers = new ArrayList<>(getPackageManager().queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY));
        ArrayList<ComponentName> excluded = new ArrayList<>();
        for (ResolveInfo info : handlers) if (info.activityInfo.packageName.equals("com.google.android.tv.frameworkpackagestubs"))
            excluded.add(new ComponentName(info.activityInfo.packageName, info.activityInfo.name));
        handlers.removeIf(info -> info.activityInfo.packageName.equals("com.google.android.tv.frameworkpackagestubs"));
        if (handlers.isEmpty()) return false;
        if (handlers.size() == 1) {
            ResolveInfo handler = handlers.get(0);
            intent.setComponent(new ComponentName(handler.activityInfo.packageName, handler.activityInfo.name));
        } else {
            Intent chooser = Intent.createChooser(intent, "Choose a file");
            chooser.putExtra(Intent.EXTRA_EXCLUDE_COMPONENTS, excluded.toArray(new ComponentName[0]));
            intent = chooser;
        }
        try { startActivityForResult(intent, request); return true; }
        catch (ActivityNotFoundException unavailable) { return false; }
    }
    private void downloads() {
        if (Build.VERSION.SDK_INT > 29) { pick(); return; }
        if (checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.READ_EXTERNAL_STORAGE}, STORAGE); return;
        }
        File directory = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
        File[] files = directory.listFiles(f -> f.isFile() && f.getName().toLowerCase(Locale.ROOT).endsWith(".apkm"));
        if (files == null || files.length == 0) { show("No APKM files found", "Place the original APKM in the TV's Download folder, or use Choose APKM."); return; }
        String wanted = "_" + support.version + "-" + support.versionCode + "_";
        Arrays.sort(files, Comparator.comparing((File f) -> !f.getName().contains(wanted)).thenComparing(File::getName));
        String[] names = new String[files.length], details = new String[files.length];
        int[] marks = new int[files.length];
        for (int i = 0; i < files.length; i++) {
            names[i] = files[i].getName();
            details[i] = String.format(Locale.ROOT, "%.1f MB · Download folder", files[i].length() / 1048576.0);
            marks[i] = names[i].contains(wanted) ? StudioLayout.SUPPORTED
                : names[i].matches("com\\.kick\\.mobile_[0-9.]+-[0-9]+_.*") ? StudioLayout.OTHER_VERSION : 0;
        }
        layout.files("Original APKM in Downloads", "Choose the file you downloaded from APKMirror.",
            "This release patches Kick for Android TV " + support.version + " (build " + support.versionCode + ") only.",
            names, details, marks, which -> start(Uri.fromFile(files[which])));
    }
    @Override public void onRequestPermissionsResult(int request, String[] permissions, int[] grants) {
        super.onRequestPermissionsResult(request, permissions, grants);
        if (request == STORAGE && grants.length > 0 && grants[0] == PackageManager.PERMISSION_GRANTED) downloads();
    }
    private void start(Uri uri) {
        if (busy) { show("Already working", "Wait for the current operation or cancel it first."); return; }
        if (!"content".equals(uri.getScheme()) && !"file".equals(uri.getScheme())) { show("Unsupported file", "Select a local APKM file."); return; }
        busy = true; result = null; cancelled = new AtomicBoolean(); final AtomicBoolean signal = cancelled;
        cancelTitle = "Cancel patching?"; cancelLabel = "Cancel patching";
        setInputs(false); setOutputs(false);
        layout.working(true); layout.progress(0, null);
        Ui.enable(cancel, true); cancel.requestFocus();
        executor.execute(() -> {
            File input = new File(getCacheDir(), "selected.apkm");
            try {
                if (getCacheDir().getUsableSpace() < 450L * 1024 * 1024) throw new IOException("At least 450 MB of free app storage is needed.");
                try (InputStream in = getContentResolver().openInputStream(uri); OutputStream out = new FileOutputStream(input)) {
                    if (in == null) throw new IOException("Cannot open this file.");
                    PatchEngine.transfer(in, out, 256L * 1024 * 1024, signal);
                }
                long started = SystemClock.elapsedRealtime();
                File completed = new PatchEngine(this).patch(input, (stage, percent) -> ui(() -> layout.progress(percent, stage)), signal);
                ui(() -> {
                    result = completed; layout.seconds = Math.max(1, (SystemClock.elapsedRealtime() - started) / 1000);
                    finishWork(); enableOutput();
                    showContext(3); install.post(() -> install.requestFocus());
                });
            } catch (Exception error) {
                android.util.Log.e("KickPatcher", "Patch failed", error);
                ui(() -> {
                    finishWork();
                    File previous = new File(getFilesDir(), "output/kick-mod.apk");
                    if (supportedOutput(previous)) { result = previous; enableOutput(); }
                    showContext(1); layout.focusPrimary();
                    if (signal.get()) layout.toast("Cancelled. Nothing was installed.");
                    else layout.message(StudioLayout.ERROR, "Could not patch this file", explain(error), "Choose another file", null, null, null);
                });
            } finally { if (input.exists() && !input.delete()) android.util.Log.w("KickPatcher", "Cannot remove temporary input"); }
        });
    }
    private void ui(Runnable action) { runOnUiThread(() -> { if (!closed) action.run(); }); }
    private void finishWork() { busy = false; setInputs(true); if (result != null) setOutputs(true); layout.working(false); layout.focusPrimary(); }
    private void enableOutput() { setOutputs(true); showContext(activeStep); }
    private String message(Exception error) { String value = error.getMessage(); return value == null ? error.getClass().getSimpleName() : value; }
    private String explain(Exception error) {
        String value = message(error);
        if (!value.contains("APKM") && !value.contains("original")) return value;
        return value + " This patcher works with the original Kick for Android TV " + support.version + " (build " + support.versionCode + "). Nothing was installed.";
    }
    private void show(String title, String message) { layout.message(StudioLayout.INFO, title, message, "OK", null, null, null); }
    private void fail(String title, String message) { layout.message(StudioLayout.ERROR, title, message, "OK", null, null, null); }
    private void confirmCancel() {
        layout.message(StudioLayout.WARN, cancelTitle, "The current operation will stop. No app has been installed and your original file stays unchanged.",
            "Keep working", null, cancelLabel, () -> {
                if (!busy) return;
                cancelled.set(true); Ui.enable(cancel, false);
                layout.toast("Cancelling after the current step…");
            });
    }

    private boolean signatureCompatible() throws Exception {
        PackageManager manager = getPackageManager();
        int flags = PackageManager.GET_SIGNATURES;
        if (Build.VERSION.SDK_INT >= 28) flags |= PackageManager.GET_SIGNING_CERTIFICATES;
        PackageInfo candidate = manager.getPackageArchiveInfo(result.getAbsolutePath(), flags);
        if (candidate == null || !"com.kick.mobile.mod".equals(candidate.packageName) || signatures(candidate) == null)
            throw new IOException("The output is not a signed Kick MOD APK.");
        try {
            PackageInfo installed = manager.getPackageInfo(candidate.packageName, flags);
            if (!Arrays.equals(signatures(installed), signatures(candidate))) {
                show("A different signing key is already installed", "Your current Kick MOD uses a different key. Android cannot update it with this TV's key. Your installed app and its data have not been changed. Save the APK if you want to keep it."); return false;
            }
        } catch (PackageManager.NameNotFoundException absent) { /* Pierwsza instalacja. */ }
        return true;
    }
    private Signature[] signatures(PackageInfo info) {
        if (Build.VERSION.SDK_INT >= 28 && info.signingInfo != null) return info.signingInfo.getApkContentsSigners();
        return info.signatures;
    }
    private void install() {
        if (busy) return;
        if (result == null) { showContext(3); return; }
        try {
            if (!signatureCompatible()) return;
            if (!getPackageManager().canRequestPackageInstalls()) {
                startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + getPackageName())));
                show("Allow installation", "Allow this patcher to install apps in system settings, then select Install on this TV again."); return;
            }
            busy = true; cancelled = new AtomicBoolean(); cancelTitle = "Cancel installation?"; cancelLabel = "Cancel installation";
            setInputs(false); setOutputs(false);
            layout.toast("Preparing the system installer…");
            executor.execute(() -> {
                try {
                    Installer.submit(this, result, "com.kick.mobile.mod", cancelled);
                    ui(() -> { finishWork(); enableOutput(); layout.toast("Waiting for Android's installation dialog…"); });
                } catch (Exception error) {
                    ui(() -> { finishWork(); enableOutput(); fail("Installation could not start", message(error)); });
                }
            });
        } catch (Exception error) { fail("Cannot install", message(error)); }
    }
    private void export() {
        if (busy) return;
        if (result == null) { showContext(4); return; }
        if (launchPicker(new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/vnd.android.package-archive")
            .addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE, support.outputName()), EXPORT)) return;
        if (Build.VERSION.SDK_INT < 29) { show("File picker unavailable", "Install a document provider to save a copy. You can still install the app directly from the patcher."); return; }
        try {
            ContentValues values = new ContentValues();
            values.put(android.provider.MediaStore.Downloads.DISPLAY_NAME, support.outputName());
            values.put(android.provider.MediaStore.Downloads.MIME_TYPE, "application/vnd.android.package-archive");
            values.put(android.provider.MediaStore.Downloads.RELATIVE_PATH, "Download/KickPatcher");
            values.put(android.provider.MediaStore.Downloads.IS_PENDING, 1);
            Uri uri = getContentResolver().insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
            if (uri == null) throw new IOException("Cannot create the output file in Downloads.");
            saveTo(uri, true);
        } catch (Exception error) { fail("Could not save APK", message(error)); }
    }
    @Override protected void onActivityResult(int request, int response, Intent data) {
        super.onActivityResult(request, response, data);
        if (response != RESULT_OK || data == null || data.getData() == null) return;
        if (request == PICK) start(data.getData());
        else if (request == EXPORT && result != null) saveTo(data.getData(), false);
    }
    private void saveTo(Uri uri, boolean publishDownload) {
            File source = result;
            busy = true; cancelled = new AtomicBoolean(); cancelTitle = "Stop saving?"; cancelLabel = "Stop saving";
            setInputs(false); setOutputs(false);
            layout.saving();
            Ui.enable(cancel, true); cancel.requestFocus();
            executor.execute(() -> {
                try {
                    try (InputStream in = new FileInputStream(source); OutputStream out = getContentResolver().openOutputStream(uri, "wt")) {
                        if (out == null) throw new IOException("Cannot write selected destination.");
                        PatchEngine.transfer(in, out, 300L * 1024 * 1024, cancelled);
                    }
                    if (publishDownload && Build.VERSION.SDK_INT >= 29) {
                        ContentValues values = new ContentValues(); values.put(android.provider.MediaStore.Downloads.IS_PENDING, 0);
                        getContentResolver().update(uri, values, null, null);
                    }
                    ui(() -> { finishWork(); enableOutput(); layout.toast(publishDownload ? "Saved to Download / KickPatcher" : "Saved to the destination you selected"); });
                } catch (Exception error) {
                    if (publishDownload) try { getContentResolver().delete(uri, null, null); } catch (RuntimeException cleanup) { android.util.Log.w("KickPatcher", "Cannot remove incomplete export", cleanup); }
                    ui(() -> { finishWork(); enableOutput(); fail("Could not save APK", message(error)); });
                }
            });
    }
    @Override public void onBackPressed() {
        if (layout.dismiss()) return;
        if (busy) confirmCancel();
        else if (activeStep > 0) { showContext(activeStep <= 2 ? 0 : 1); layout.focusPrimary(); }
        else super.onBackPressed();
    }
    private boolean supportedOutput(File apk) {
        if (!apk.isFile()) return false;
        File marker = new File(apk.getParentFile(), "profile.sha256");
        if (marker.length() != 64) return false;
        try (DataInputStream in = new DataInputStream(new FileInputStream(marker))) {
            byte[] identity = new byte[64]; in.readFully(identity);
            if (!support.identity.equals(new String(identity, "US-ASCII"))) return false;
        } catch (IOException error) { return false; }
        PackageInfo info = getPackageManager().getPackageArchiveInfo(apk.getAbsolutePath(), 0);
        return info != null && "com.kick.mobile.mod".equals(info.packageName) && UpdateClient.code(info) == support.versionCode;
    }

    private void setAvailableUpdate(UpdateClient.Candidate candidate) throws Exception {
        long current = UpdateClient.code(getPackageManager().getPackageInfo(getPackageName(), 0));
        availableUpdate = candidate.code > current ? candidate : null;
        showUpdateState();
    }
    private void showUpdateState() { layout.updateState(availableUpdate == null ? "Updates" : "Update ready", availableUpdate != null); }

    private void openUpdates() {
        if (busy) return;
        if (getPackageName().endsWith(".debug")) {
            show("Development build", "Automatic updates are available in the release patcher. DEBUG stays separate from the release app."); return;
        }
        if (availableUpdate == null) { checkUpdates(true); return; }
        UpdateClient.Candidate candidate = availableUpdate;
        layout.message(StudioLayout.GOOD, "Patcher " + candidate.version + " is available",
            "It adds a tested profile for Kick Android TV " + candidate.kickVersion + ". The update is downloaded and verified on this TV, then Android asks for your approval. Your signing key and patcher data are kept.",
            "Download update", () -> installUpdate(candidate), "Later", null);
    }

    private void checkUpdates(boolean manual) {
        if (closed || busy || getPackageName().endsWith(".debug")) return;
        if (checkingUpdate) { if (manual) layout.toast("Checking for updates…"); return; }
        SharedPreferences prefs = getSharedPreferences("updates", MODE_PRIVATE);
        long now = System.currentTimeMillis(), last = prefs.getLong("checked", 0);
        long interval = prefs.getBoolean("ok", false) ? 6 * 60 * 60 * 1000L : 15 * 60 * 1000L;
        if (!manual && now >= last && now - last < interval) return;
        checkingUpdate = true;
        if (manual) layout.updateState("Checking…", false);
        updateExecutor.execute(() -> {
            try {
                UpdateClient.Candidate candidate = UpdateClient.check(stopCheck);
                org.json.JSONObject cached = new org.json.JSONObject();
                cached.put("format", 1).put("versionCode", candidate.code).put("versionName", candidate.version)
                    .put("kickVersion", candidate.kickVersion).put("size", candidate.size).put("apkUrl", candidate.url).put("sha256", candidate.sha256);
                prefs.edit().putLong("checked", System.currentTimeMillis()).putBoolean("ok", true).putString("candidate", cached.toString()).apply();
                ui(() -> {
                    checkingUpdate = false;
                    try {
                        setAvailableUpdate(candidate);
                        if (manual && !busy) {
                            if (availableUpdate != null) openUpdates();
                            else show("Your patcher is up to date", "This patcher supports Kick Android TV " + support.version + ". Checks run automatically every six hours while opening or resuming the app. A newer Kick needs a tested patcher release first.");
                        }
                    } catch (Exception error) { android.util.Log.w("KickPatcher", "Cannot compare update versions", error); }
                });
            } catch (Exception error) {
                prefs.edit().putLong("checked", System.currentTimeMillis()).putBoolean("ok", false).apply();
                ui(() -> {
                    checkingUpdate = false;
                    showUpdateState();
                    if (manual && !busy) fail("Could not check for updates", "Patching still works offline with the bundled profile. Try again later.\n\n" + message(error));
                });
            }
        });
    }

    private void installUpdate(UpdateClient.Candidate candidate) {
        if (busy) return;
        if (!getPackageManager().canRequestPackageInstalls()) {
            startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + getPackageName())));
            show("Allow patcher updates", "Allow this patcher as an installation source, then select Download update again."); return;
        }
        busy = true; cancelled = new AtomicBoolean(); cancelTitle = "Cancel the update?"; cancelLabel = "Cancel update";
        final AtomicBoolean signal = cancelled;
        setInputs(false); setOutputs(false);
        layout.updating(candidate.version);
        Ui.enable(cancel, true); cancel.requestFocus();
        updateExecutor.execute(() -> {
            File apk = null;
            try {
                apk = UpdateClient.download(this, candidate, value -> ui(() ->
                    layout.progress(value, value >= 94 ? "Verifying the update signature on this TV." : null)), signal);
                Delta.check(signal);
                Installer.submit(this, apk, getPackageName(), signal);
                ui(() -> { finishWork(); enableOutput(); layout.toast("Approve the patcher update in Android's dialog"); });
            } catch (Exception error) {
                android.util.Log.w("KickPatcher", "Patcher update failed", error);
                ui(() -> {
                    finishWork(); enableOutput();
                    if (signal.get()) layout.toast("Update cancelled");
                    else fail("Could not update the patcher", message(error));
                });
            } finally { if (apk != null && apk.exists() && !apk.delete()) android.util.Log.w("KickPatcher", "Cannot remove downloaded update."); }
        });
    }

    @Override protected void onDestroy() {
        closed = true; cancelled.set(true); stopCheck.set(true);
        if (layout != null) layout.close();
        executor.shutdownNow(); updateExecutor.shutdownNow(); super.onDestroy();
    }
}
