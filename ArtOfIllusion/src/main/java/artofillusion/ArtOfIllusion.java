/* Copyright (C) 1999-2013 by Peter Eastman
   Changes copyright (C) 2016-2026 by Maksim Khramov
   Changes copyright (C) 2016 by Petri Ihalainen

   This program is free software; you can redistribute it and/or modify it under the
   terms of the GNU General Public License as published by the Free Software
   Foundation; either version 2 of the License, or (at your option) any later version.

   This program is distributed in the hope that it will be useful, but WITHOUT ANY
   WARRANTY; without even the implied warranty of MERCHANTABILITY or FITNESS FOR A
   PARTICULAR PURPOSE.  See the GNU General Public License for more details. */

package artofillusion;

import artofillusion.image.*;
import artofillusion.image.filter.ImageFilter;
import artofillusion.keystroke.*;
import artofillusion.material.*;
import artofillusion.math.*;
import artofillusion.object.*;
import artofillusion.script.*;
import artofillusion.texture.*;
import artofillusion.ui.*;
import artofillusion.view.*;
import buoy.widget.*;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.AppenderBase;
import groovy.lang.GroovyShell;
import java.io.*;
import java.nio.file.Files;

import java.nio.file.Paths;
import java.util.*;
import java.util.function.Function;
import java.util.prefs.Preferences;
import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import lombok.Getter;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.LoggerFactory;

import static org.slf4j.Logger.ROOT_LOGGER_NAME;

/**
 * This is the main class for Art of Illusion. All of its methods and variables
 * are static, so no instance of this class ever gets created. It starts up the
 * application, and maintains global variables.
 */
@Slf4j
public class ArtOfIllusion {

    @Getter
    private static final GroovyShell shell = AppShell.getShell();

    public static final String APP_DIRECTORY;
    public static final String TEXTURES_DIRECTORY;
    public static final String PLUGIN_DIRECTORY;
    public static final String TOOL_SCRIPT_DIRECTORY;
    public static final String OBJECT_SCRIPT_DIRECTORY;
    public static final String STARTUP_SCRIPT_DIRECTORY;
    public static final ImageIcon APP_ICON;

    private static ApplicationPreferences preferences;
    private static ObjectInfo[] clipboardObject;
    private static Texture[] clipboardTexture;
    private static Material[] clipboardMaterial;
    private static ImageMap[] clipboardImage;
    private static final List<EditingWindow> windows = new ArrayList<>();
    private static final Map<String, String> classTranslations = new HashMap<>();
    private static int numNewWindows = 0;

    static {

        Thread.setDefaultUncaughtExceptionHandler((t, e) -> log.atError().setCause(e).log("Caught exception: " + e.getMessage()));

        // Set up the standard directories.
        APP_DIRECTORY = AppPath.getAppPath();
        TEXTURES_DIRECTORY = Paths.get(APP_DIRECTORY, "Textures and Materials").toString();
        PLUGIN_DIRECTORY = Paths.get(APP_DIRECTORY, "Plugins").toString();
        TOOL_SCRIPT_DIRECTORY = Paths.get(APP_DIRECTORY, "Scripts", "Tools").toString();
        OBJECT_SCRIPT_DIRECTORY = Paths.get(APP_DIRECTORY, "Scripts", "Objects").toString();
        STARTUP_SCRIPT_DIRECTORY = Paths.get(APP_DIRECTORY, "Scripts", "Startup").toString();

        APP_ICON = AppIcon.getAppIcon();

        // Build a table of classes which have moved.
        try {
            Properties translations = new Properties();
            translations.load(Thread.currentThread().getContextClassLoader().getResourceAsStream("mappings.properties"));
            classTranslations.putAll((Map) translations);
        } catch (IOException ioe) {
        }

    }

    public static void main(String[] args) {
        Translate.setLocale(Locale.getDefault());
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (ReflectiveOperationException | UnsupportedLookAndFeelException ex) {
        }

        JPopupMenu.setDefaultLightWeightPopupEnabled(false);
        ToolTipManager.sharedInstance().setLightWeightPopupEnabled(false);

        TitleWindow title = new TitleWindow().show();

        PluginRegistry.addCategory(Plugin.class);
        PluginRegistry.addCategory(Renderer.class);
        PluginRegistry.addCategory(Translator.class);
        PluginRegistry.addCategory(ModellingTool.class);
        PluginRegistry.addCategory(Texture.class);
        PluginRegistry.addCategory(Material.class);
        PluginRegistry.addCategory(TextureMapping.class);
        PluginRegistry.addCategory(MaterialMapping.class);
        PluginRegistry.addCategory(ImageFilter.class);
        PluginRegistry.addCategory(artofillusion.procedural.Module.class);

        PluginRegistry.addCategory(artofillusion.preferences.PreferencesEditor.class);

        PluginRegistry.registerPlugin(new ArtOfIllusion.AssetsFolderWatcher());
        PluginRegistry.registerPlugin(new UniformTexture());
        PluginRegistry.registerPlugin(new ImageMapTexture());
        PluginRegistry.registerPlugin(new ProceduralTexture2D());
        PluginRegistry.registerPlugin(new ProceduralTexture3D());
        PluginRegistry.registerPlugin(new UniformMaterial());
        PluginRegistry.registerPlugin(new ProceduralMaterial3D());
        PluginRegistry.registerPlugin(new UniformMapping());
        PluginRegistry.registerPlugin(new ProjectionMapping());
        PluginRegistry.registerPlugin(new CylindricalMapping());
        PluginRegistry.registerPlugin(new SphericalMapping());
        PluginRegistry.registerPlugin(new UVMapping());
        PluginRegistry.registerPlugin(new LinearMapping3D());
        PluginRegistry.registerPlugin(new LinearMaterialMapping());
        PluginRegistry.registerResource("TranslateBundle", "artofillusion", ArtOfIllusion.class.getClassLoader(), "artofillusion");
        PluginRegistry.registerPlugin(new LoggingListener());

        List<String> pluginsLoadResults = PluginRegistry.scanPlugins();
        ThemeManager.initThemes();
        preferences = new ApplicationPreferences();
        KeystrokeManager.loadRecords();
        ViewerCanvas.addViewerControl(new ViewerOrientationControl());
        ViewerCanvas.addViewerControl(new ViewerPerspectiveControl());
        ViewerCanvas.addViewerControl(new ViewerScaleControl());
        ViewerCanvas.addViewerControl(new ViewerNavigationControl());

        //TODO: Replace with PluginRegistry.notifyPlugins
        for (Plugin plugin : PluginRegistry.getPlugins(Plugin.class)) {
            try {
                plugin.processMessage(Plugin.APPLICATION_STARTING);
            } catch (Throwable tx) {
                log.atError().setCause(tx).log("Plugin starting error: {}", tx.getMessage());
                pluginsLoadResults.add(Translate.text("pluginInitError", plugin.getClass().getSimpleName()));
            }
        }

        runStartupScripts();

        for (String arg : args) {
            try {
                newWindow(new Scene(new File(arg), true));
            } catch (IOException ex) {
                log.atError().setCause(ex).log("Error loading scene: {}", ex.getMessage());
            }
        }

        if (numNewWindows == 0) {
            newWindow();
        }
        if (!pluginsLoadResults.isEmpty()) {
            showErrors(pluginsLoadResults);
        }
        title.dispose();
    }

    /**
     * Get the complete version number of Art of Illusion.
     */
    public static String getVersion() {
        return getMajorVersion() + ".0";
    }

    /**
     * Get the major part of the version number of Art of Illusion.
     */
    public static String getMajorVersion() {
        return "3.2";
    }

    public static String getBuildInfo() {
        return java.util.Objects.toString(ArtOfIllusion.class.getPackage()
                .getImplementationVersion(), "Missing Build Data!");
    }

    /**
     * Get the application preferences object.
     */
    public static ApplicationPreferences getPreferences() {
        return preferences;
    }

    /**
     * Create a new Scene, and display it in a window.
     */
    public static void newWindow() {
        Scene theScene = new Scene();
        CoordinateSystem coords = new CoordinateSystem(new Vec3(0.0, 0.0, Camera.DEFAULT_DISTANCE_TO_SCREEN), new Vec3(0.0, 0.0, -1.0), Vec3.vy());
        ObjectInfo info = new ObjectInfo(new SceneCamera(), coords, "Camera 1");
        theScene.addObject(info, (UndoRecord) null);

        info = new ObjectInfo(new DirectionalLight(new RGBColor(1.0f, 1.0f, 1.0f), 0.8f), coords.duplicate(), "Light 1");
        theScene.addObject(info, (UndoRecord) null);

        newWindow(theScene);
    }

    /**
     * Create a new window for editing the specified scene.
     */
    public static void newWindow(final Scene scene) {
        // New windows should always be created on the event thread.

        numNewWindows++;
        SwingUtilities.invokeLater(new Runnable() {
            @Override
            public void run() {
                LayoutWindow fr = new LayoutWindow(scene);
                windows.add(fr);
                fr.setVisible(true);
                fr.arrangeDockableWidgets();

                /* If the user opens a file immediately after running the program,
         * close the empty scene window. Delayed to work around timing bugs
         * when interacting with macOS and GLJPanels.
                 */
                SwingWorker<Boolean, Void> autoCloseUnmodified = new SwingWorker<>() {
                    @Override
                    public Boolean doInBackground() {
                        try {
                            Thread.sleep(1000); //500 worked; 250 failed
                        } catch (InterruptedException ex) {
                            log.atError().setCause(ex).log("Swing background process interrupted: {}", ex.getMessage());
                        }

                        for (EditingWindow window : windows) {
                            if (window instanceof LayoutWindow layoutWindow
                                    && window != fr
                                    && layoutWindow.getScene().getName() == null
                                    && layoutWindow.isModified() == false) {
                                closeWindow(window);
                            }
                        }
                        return true;
                    }

                    @Override
                    public void done() {
                        try {
                            get();
                        } catch (InterruptedException ignore) {
                        } catch (java.util.concurrent.ExecutionException ex) {
                            String why;
                            Throwable cause = ex.getCause();
                            why = Objects.requireNonNullElse(cause, ex).getMessage();
                            log.atError().setCause(ex).log("Swing background process interrupted: {}", why);
                        }
                    }
                };
                autoCloseUnmodified.execute();
            }
        });
    }

    /**
     * Add a window to the list of open windows.
     */
    public static void addWindow(EditingWindow win) {
        windows.add(win);
    }

    /**
     * Close a window.
     */
    public static void closeWindow(EditingWindow win) {
        if (win.confirmClose()) {
            windows.remove(win);
        }
        if (windows.isEmpty()) {
            quit();
        }
    }

    /**
     * Get a list of all open windows.
     */
    public static EditingWindow[] getWindows() {
        return windows.toArray(EditingWindow[]::new);
    }

    /**
     * Quit Art of Illusion.
     */
    public static void quit() {
        for (int i = windows.size() - 1; i >= 0; i--) {
            EditingWindow win = windows.get(i);
            if (win.confirmClose()) {
                windows.remove(win);
            }
            if (windows.contains(win)) {
                return;
            }
        }
        System.exit(0);
    }

    /**
     * Execute all startup scripts.
     */
    private static void runStartupScripts() {
        String[] files = new File(STARTUP_SCRIPT_DIRECTORY).list();
        if (null == files) {
            return;
        }


        for (String file : files) {
            String language = ScriptRunner.getLanguageForFilename(file);
            if (language == ScriptRunner.UNKNOWN_LANGUAGE) {
                log.atError().log("{}: {}", Translate.text("unsupportedFileExtension"), file);
            } else {
                try {
                    String script = loadFile(new File(STARTUP_SCRIPT_DIRECTORY, file));
                    ScriptRunner.executeScript(language, script);
                } catch (IOException ex) {
                    log.atError().setCause(ex).log("Unable to load script file {} due {}", file, ex.getMessage());
                } catch (NoClassDefFoundError ex) {
                    log.atError().setCause(ex).log("Unable to execute script file {} due {}", file, ex.getMessage());
                }
            }
        }
    }

    /**
     * Get a class specified by name. This checks both the system classes, and
     * all plugins. It also accounts for classes which changed packages in
     * version 1.3.
     */
    public static Class<?> getClass(String name) throws ClassNotFoundException {
        try {
            return lookupClass(name);
        } catch (ClassNotFoundException ex) {
            int i = name.indexOf('$');
            if (i == -1) {
                String newName = classTranslations.get(name);
                if (newName == null) {
                    throw ex;
                }
                return lookupClass(newName);
            }
            String newName = classTranslations.get(name.substring(0, i));
            if (newName == null) {
                throw ex;
            }
            return lookupClass(newName + name.substring(i));
        }
    }

    private static Class<?> lookupClass(String name) throws ClassNotFoundException {
        try {
            return Class.forName(name);
        } catch (ClassNotFoundException ex) {
        }
        List<ClassLoader> pluginLoaders = PluginRegistry.getPluginClassLoaders();
        for (int i = 0; i < pluginLoaders.size(); i++) {
            try {
                return pluginLoaders.get(i).loadClass(name);
            } catch (ClassNotFoundException ex) {
                if (i == pluginLoaders.size() - 1) {
                    throw ex;
                }
            }
        }
        return null;
    }

    /**
     * This is a utility routine which loads a file from disk.
     */
    public static String loadFile(File f) throws IOException {
        return Files.readString(f.toPath());
    }

    /**
     * Save a scene to a file. This method returns true if the scene is
     * successfully saved, false if an error occurs.
     */
    public static boolean saveScene(Scene sc, LayoutWindow fr) {
        // Create the file.

        try {
            File f = new File(sc.getDirectory(), sc.getName());
            sc.writeToFile(f);

            for (Plugin plugin : PluginRegistry.getPlugins(Plugin.class)) {
                try {
                    plugin.onSceneSaved(f, fr);
                } catch (Throwable tx) {
                    log.atError().setCause(tx).log("Error saving scene: {}", tx.getMessage());
                    new BStandardDialog("", UIUtilities.breakString(Translate.text("pluginNotifyError", plugin.getClass().getSimpleName())), BStandardDialog.ERROR).showMessageDialog(null);
                }
            }
            RecentFiles.addRecentFile(f);
        } catch (IOException ex) {
            new BStandardDialog("", new String[]{Translate.text("errorSavingScene"), ex.getMessage() == null ? "" : ex.getMessage()}, BStandardDialog.ERROR).showMessageDialog(fr);
            return false;
        }
        return true;
    }

    /**
     * Prompt the user to select a scene file, then open a new window containing
     * it. The BFrame is used for displaying dialogs.
     */
    public static void openScene(BFrame fr) {
        JFileChooser chooser =  new JFileChooser();
        chooser.setFileSelectionMode(JFileChooser.FILES_ONLY);
        chooser.setDialogTitle(Translate.text("openScene"));
        Optional.ofNullable(currentDirectory).ifPresent(dir -> chooser.setCurrentDirectory(new File(dir)));


        //fully qualified path, as otherwise conflicts with an AWT class.
        javax.swing.filechooser.FileFilter sceneFilter = new FileNameExtensionFilter(Translate.text("fileFilter.aoi"), "aoi");
        chooser.setAcceptAllFileFilterUsed(true);
        chooser.addChoosableFileFilter(sceneFilter);

        Preferences pref = Preferences.userNodeForPackage(ArtOfIllusion.class);
        javax.swing.filechooser.FileFilter filter = pref.getBoolean("FilterSceneFiles", true) ? sceneFilter : chooser.getAcceptAllFileFilter();
        chooser.setFileFilter(filter);
        if (chooser.showOpenDialog(fr.getComponent()) != JFileChooser.APPROVE_OPTION) {
            return;
        }

        pref.putBoolean("FilterSceneFiles", chooser.getFileFilter() == sceneFilter);
        setCurrentDirectory(chooser.getCurrentDirectory().getAbsolutePath());
        openScene(chooser.getSelectedFile(), fr);
    }

    /**
     * Load a scene from a file, and open a new window containing it. The BFrame
     * is used for displaying dialogs.
     */
    public static void openScene(File file, BFrame frame) {
        // Open the file and read the scene.

        try (LoadEventListener el = new LoadEventListener()) {

            Scene scene = new Scene(file, true);
            List<String> errors = scene.getErrors();
            List<String> eventErrors = el.getEventMessages();

            if (errors.isEmpty() && eventErrors.isEmpty()) {
            } else {
                List<String> allErrors = new ArrayList<>();
                allErrors.add(Translate.text("errorLoadingScenePart"));
                allErrors.addAll(eventErrors);
                allErrors.addAll(errors);

                showErrors(allErrors);
            }

            newWindow(scene);
            RecentFiles.addRecentFile(file);
        } catch (InvalidObjectException ex) {
            MessageDialog.create().withOwner(frame.getComponent()).error(UIUtilities.breakString(Translate.text("errorLoadingWholeScene")));
        } catch (IOException ex) {
            new BStandardDialog("", new String[]{Translate.text("errorLoadingFile"), ex.getMessage() == null ? "" : ex.getMessage()}, BStandardDialog.ERROR).showMessageDialog(frame);
        }
    }

    public static void showErrors(Map<String, Throwable> errors) {
        Function<Map.Entry<String, Throwable>, String> tmss = (Map.Entry<String, Throwable> t) -> "Plugin: "
                + t + " throw: " + t.getValue().getMessage()
                + " with" + Arrays.toString(t.getValue().getStackTrace());
        List<String> err = errors.entrySet().stream().map(tmss).collect(java.util.stream.Collectors.toList());
        showErrors(err);
    }

    public static void showErrors(List<String> errors) {
        JTextArea area = new JTextArea(String.join("\n\n", errors));
        area.setPreferredSize(new java.awt.Dimension(500, 200));
        area.setFont(area.getFont().deriveFont(12f));
        area.setLineWrap(true);
        area.setEditable(false);
        area.setWrapStyleWord(true);
        MessageDialog.create().error(area);
    }

    /**
     * Copy a list of objects to the clipboard, so they can be pasted into
     * either the same scene or a different one.
     */
    public static void copyToClipboard(ObjectInfo[] obj, Scene scene) {
        // First, make a list of all textures used by the objects.
        org.greenrobot.eventbus.EventBus.getDefault().post(new ClipboardChangedEvent(obj.length));
        List<Texture> textures = new ArrayList<>();
        for (ObjectInfo co : obj) {
            Object3D object = co.getObject();
            Texture tex = co.getObject().getTexture();
            if (tex instanceof LayeredTexture) {
                LayeredMapping map = (LayeredMapping) object.getTextureMapping();
                Texture[] layer = map.getLayers();
                for (int j = 0; j < layer.length; j++) {
                    Texture dup = layer[j].duplicate();
                    dup.setID(layer[j].getID());
                    textures.add(dup);
                    map.setLayer(j, dup);
                    map.setLayerMapping(j, map.getLayerMapping(j).duplicate(object, dup));
                }
            } else if (tex != null) {
                Texture dup = tex.duplicate();
                dup.setID(tex.getID());
                textures.add(dup);
                object.setTexture(dup, object.getTextureMapping().duplicate(object, dup));
            }
        }

        // Next, make a list of all materials used by the objects.
        List<Material> materials = new ArrayList<>();
        for (ObjectInfo obj1 : obj) {
            Object3D object = obj1.getObject();
            Material mat = obj1.getObject().getMaterial();
            if (mat != null) {
                Material dup = mat.duplicate();
                dup.setID(mat.getID());
                materials.add(dup);
                object.setMaterial(dup, object.getMaterialMapping().duplicate(object, dup));
            }
        }

        // Now make a list of all ImageMaps used by any of them.
        List<ImageMap> images = new ArrayList<>();
        for (ImageMap map : scene.getImages()) {
            if (textures.stream().anyMatch(texture -> texture.usesImage(map)) || materials.stream().anyMatch(material -> material.usesImage(map))) {
                images.add(map);
            }
        }

        // Save all of them to the appropriate arrays.
        clipboardObject = obj;
        clipboardTexture = textures.toArray(Texture[]::new);
        clipboardMaterial = materials.toArray(Material[]::new);
        clipboardImage = images.toArray(ImageMap[]::new);
    }

    /**
     * Paste the contents of the clipboard into a window.
     */
    public static void pasteClipboard(LayoutWindow win) {
        if (clipboardObject == null) {
            return;
        }
        Scene scene = win.getScene();
        UndoRecord undo = new UndoRecord(win);
        win.setUndoRecord(undo);
        int[] sel = win.getSelectedIndices();

        // First, add any new image maps to the scene.
        for (ImageMap map : clipboardImage) {
            if (scene.getImages().stream().anyMatch(image -> image.getID() == map.getID())) {
                continue;
            }
            scene.addImage(map);
        }

        // Now add any new textures.
        for (Texture match : clipboardTexture) {
            Texture newTex = ArtOfIllusion.getSceneTextureOrAdd(scene, match);

            for (ObjectInfo cObj: clipboardObject) {
                Object3D object = cObj.getObject();
                Texture current = object.getTexture();
                if (current != null) {
                    ParameterValue[] newParamValues = copyObjectParameters(object);
                    if (current == match) {
                        cObj.setTexture(newTex, object.getTextureMapping().duplicate(object, newTex));
                    } else if (current instanceof LayeredTexture) {
                        LayeredMapping map = (LayeredMapping) object.getTextureMapping();
                        map = (LayeredMapping) map.duplicate();
                        cObj.setTexture(new LayeredTexture(map), map);
                        Texture[] layer = map.getLayers();
                        for (int k = 0; k < layer.length; k++) {
                            if (layer[k] == match) {
                                map.setLayer(k, newTex);
                                map.setLayerMapping(k, map.getLayerMapping(k).duplicate(object, newTex));
                            }
                        }
                    }
                    object.setParameterValues(newParamValues);
                }
            }
        }

        // Add any new materials.
        for (Material mat : clipboardMaterial) {
            Material newMat = ArtOfIllusion.getSceneMaterialOrAdd(scene, mat);

            for (ObjectInfo cObj: clipboardObject) {
                Object3D object = cObj.getObject();
                Material current = object.getMaterial();
                if (current == mat) {
                    cObj.setMaterial(newMat, object.getMaterialMapping().duplicate(object, newMat));
                }
            }
        }

        // Finally, add the objects to the scene.

        for (ObjectInfo obj : ObjectInfo.duplicateAll(clipboardObject)) {
            win.addObject(obj, undo);
        }
        undo.addCommand(UndoRecord.SET_SCENE_SELECTION, sel);
    }

    public static Texture getSceneTextureOrAdd(Scene scene, Texture match) {
        Optional<Texture> asset = scene.getTextures().stream().filter(texture -> texture.getID() == match.getID()).findFirst();

        return asset.orElseGet(() -> {
            Texture newTex = match.duplicate();
            newTex.setID(match.getID());
            scene.addTexture(newTex);
            return newTex;
        });
    }

    public static Material getSceneMaterialOrAdd(Scene scene, Material match) {
        Optional<Material> asset = scene.getMaterials().stream().filter(material -> material.getID() == match.getID()).findFirst();

        return asset.orElseGet(() -> {
            Material newMat = match.duplicate();
            newMat.setID(match.getID());
            scene.addMaterial(newMat);
            return newMat;
        });
    }

    private static ParameterValue[] copyObjectParameters(Object3D object)  {
        ParameterValue[] oldParamValues = object.getParameterValues();
        ParameterValue[] newParamValues = new ParameterValue[oldParamValues.length];
        for (int k = 0; k < newParamValues.length; k++) {
            newParamValues[k] = oldParamValues[k].duplicate();
        }
        return newParamValues;
    }

    /**
     * Get the number of objects on the clipboard.
     */
    public static int getClipboardSize() {
        return clipboardObject == null ? 0 : clipboardObject.length;
    }

    /**
     * Get the directory in which the user most recently accessed a file.
     * Set the directory in which the user most recently accessed a file.
     */
    @Getter
    @Setter
    private static String currentDirectory;

    private static final class AssetsFolderWatcher implements Plugin {

        @Override
        public void onApplicationStarting() {
            for (String directory : List.of(TEXTURES_DIRECTORY, OBJECT_SCRIPT_DIRECTORY, TOOL_SCRIPT_DIRECTORY, STARTUP_SCRIPT_DIRECTORY)) {
                try {
                    Files.createDirectories(Paths.get(directory));
                } catch (IOException ex) {
                    log.atError().setCause(ex).log("Unable to create directory: {}", directory);
                }
            }
        }

    }

    private static final class LoggingListener extends AppenderBase<ILoggingEvent> implements Plugin {

        private final List<ILoggingEvent> events = new ArrayList<>();

        @Override
        public void onApplicationStarting() {
            LoggerContext lc = (LoggerContext) LoggerFactory.getILoggerFactory();
            Logger rootLogger = (Logger) LoggerFactory.getLogger(ROOT_LOGGER_NAME);
            this.setContext(lc);
            rootLogger.addAppender(this);
            this.start();
        }

        @Override
        public void onApplicationStopping() {
            this.stop();
        }

        public void clear() {
            events.clear();
        }

        @Override
        protected void append(ILoggingEvent event) {
            events.add(event);
        }
    }
}
