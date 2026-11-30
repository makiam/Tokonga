/* Copyright (C) 2006-2007 by Nik Trevallyn-Jones
   Changes copyright (C) 2026 by Maksim Khramov

   This program is free software; you can redistribute it and/or modify it under the
   terms of the GNU General Public License as published by the Free Software
   Foundation; either version 2 of the License, or (at your option) any later version.

   This program is distributed in the hope that it will be useful, but WITHOUT ANY
   WARRANTY; without even the implied warranty of MERCHANTABILITY or FITNESS FOR A
   PARTICULAR PURPOSE.  See the GNU General Public License for more details. */

package nik777.aoi;

import artofillusion.*;
import artofillusion.ui.ComponentsDialog;
import artofillusion.ui.Translate;
import artofillusion.ui.UIUtilities;
import buoy.event.CommandEvent;
import buoy.event.ValueChangedEvent;
import buoy.event.WidgetEvent;
import buoy.widget.*;
import java.awt.*;
import java.io.*;
import java.util.HashMap;
import java.util.Map;
import javax.swing.*;
import lombok.extern.slf4j.Slf4j;
import nik777.xlate.Xlate;

@Slf4j
public class MetaData implements Plugin, ModellingTool {
    protected Map<String, Object> global;
    protected Xlate xlate;
    protected BDialog dlg;
    protected ColumnContainer content;
    protected BComboBox keyChoice;
    protected BTextField nameField;
    protected BTextArea valueField;
    protected BButton saveButton;
    protected BButton deleteButton;
    protected BButton exportButton;
    protected BButton importButton;
    protected BButton removeButton;
    protected BButton newButton;
    protected Scene scene;
    protected MetaObject currMobj;
    protected Map<String, Object> metamap = new HashMap<>();
    protected boolean changed = false;
    protected static final String[] yesno = new String[]{Translate.text("Yes"), Translate.text("No")};

    public String getName() {
        return "Meta Data";
    }

    public void commandSelected(LayoutWindow window) {
        this.scene = window.getScene();
        if (this.content == null) {
            this.keyChoice = new BComboBox();
            this.keyChoice.addEventLink(ValueChangedEvent.class, this, "keyChanged");
            this.keyChoice.setEditable(true);
            this.nameField = new BTextField("", 15);
            this.valueField = new BTextArea(25, 60);
            this.valueField.setEditable(true);
            this.valueField.setWrapStyle(BTextArea.WRAP_WORD);
            this.valueField.addEventLink(ValueChangedEvent.class, this, "valueChanged");
            BScrollPane scroll = new BScrollPane(BScrollPane.SCROLLBAR_NEVER, BScrollPane.SCROLLBAR_AS_NEEDED);
            scroll.setContent(this.valueField);
            this.saveButton = Translate.button("save", this, "button");
            this.exportButton = Translate.button("export", this, "button");
            this.importButton = Translate.button("import", this, "button");
            this.removeButton = Translate.button("removeAll", this, "button");
            this.deleteButton = new BButton(Translate.text("delete"));
            this.deleteButton.addEventLink(CommandEvent.class, this, "button");
            RowContainer buttons = new RowContainer();
            buttons.add(this.saveButton);
            buttons.add(this.deleteButton);
            buttons.add(this.importButton);
            buttons.add(this.exportButton);
            buttons.add(this.removeButton);
            this.content = new ColumnContainer();
            RowContainer row = new RowContainer();
            row.add(Translate.label("name"), new LayoutInfo(LayoutInfo.WEST, LayoutInfo.HORIZONTAL));
            row.add(this.keyChoice);
            row.add(this.newButton = Translate.button("new", this, "button"));
            this.content.add(row);
            this.content.add(scroll);
            this.content.add(buttons);
            this.content.add(Translate.button("close", e -> close()));
        }

        this.changed = false;
        this.keyChoice.removeAll();
        this.currMobj = MetaObject.of(this.scene);
        if (this.currMobj == null) {
            this.removeButton.setEnabled(false);
        } else {
            this.currMobj.get("nik777.aoi.MetaData", this.metamap);

            for (var entry : this.metamap.entrySet()) {
                this.keyChoice.add(entry.getKey());
            }

            this.removeButton.setEnabled(true);
        }
        this.valueField.setText("");
        this.newButton.setEnabled(true);
        this.saveButton.setEnabled(false);
        this.deleteButton.setEnabled(false);
        this.exportButton.setEnabled(false);
        this.importButton.setEnabled(false);
        if (this.keyChoice.getItemCount() > 0) {
            this.keyChoice.setSelectedIndex(0);
            this.keyChanged();
        }

        this.dlg = new BDialog(window, "MetaData", true);
        this.dlg.setContent(this.content);
        this.dlg.pack();
        this.dlg.setVisible(true);
    }

    public void keyChanged() {
        if (this.currMobj != null) {
            String str = (String) this.metamap.get((String) this.keyChoice.getSelectedValue());
            if (str == null) {
                this.valueField.setText("");
                this.deleteButton.setText(Translate.text("cancel"));
            } else {
                this.valueField.setText(str);
            }
        } else {
            this.valueField.setText("");
            this.deleteButton.setText(Translate.text("cancel"));
        }

        this.newButton.setEnabled(false);
        this.saveButton.setEnabled(false);
        this.deleteButton.setEnabled(true);
        this.exportButton.setEnabled(true);
        this.importButton.setEnabled(true);
    }

    public void valueChanged() {
        this.saveButton.setEnabled(true);
    }

    public void onNewButton() {
        Component window = this.dlg.getComponent();
        JOptionPane.showInputDialog(window, Translate.text("New Metadata Key:"), "Art Of Illusion", JOptionPane.QUESTION_MESSAGE);
    }

    public void onSaveButton() {

    }

    public void button(WidgetEvent ev) {
        Widget widget = ev.getWidget();
        WindowWidget parent = UIUtilities.findWindow(widget);
        if (widget == this.newButton) {
            if (this.keyChoice.getItemCount() == 0 || this.keyChoice.getSelectedIndex() != -1) {
                this.nameField.setText("");
                ComponentsDialog dlg = new ComponentsDialog(parent, Translate.text("New Metadata Key:"), new Widget[]{this.nameField}, new String[]{"Name: "});
                if (dlg.clickedOk()) {
                    this.keyChoice.add(this.nameField.getText());
                    this.keyChoice.setSelectedValue(this.nameField.getText());
                    this.keyChanged();
                }
            }
        } else if (widget == this.saveButton) {
            this.changed = true;
            if (this.keyChoice.getSelectedIndex() == -1) {
                String newkey = (String) this.keyChoice.getSelectedValue();
                this.keyChoice.add(newkey);
                this.keyChoice.setSelectedValue(newkey);
                this.removeButton.setEnabled(true);
            }

            this.metamap.put((String) this.keyChoice.getSelectedValue(), this.valueField.getText());
            this.newButton.setEnabled(true);
            this.saveButton.setEnabled(false);
        } else if (widget == this.deleteButton) {
            if (this.deleteButton.getText().equals(Translate.text("delete"))) {
                int choice = new BStandardDialog(
                        Translate.text("Confirm"), Translate.text("deleteMetaData", this.keyChoice.getSelectedValue()), BStandardDialog.QUESTION
                ).showOptionDialog(parent, yesno, yesno[1]);
                if (choice == 1) {
                    return;
                }

                this.changed = true;
            }

            this.metamap.remove((String) this.keyChoice.getSelectedValue());
            if (this.keyChoice.getSelectedIndex() >= 0) {
                this.keyChoice.remove(this.keyChoice.getSelectedIndex());
            } else {
                String newkey = (String) this.keyChoice.getSelectedValue();
                this.keyChoice.add(newkey);
                this.keyChoice.setSelectedValue(newkey);
                this.keyChoice.remove(this.keyChoice.getSelectedIndex());
            }

            this.valueField.setText("");
            this.newButton.setEnabled(true);
            this.saveButton.setEnabled(false);
            this.deleteButton.setEnabled(false);
            this.exportButton.setEnabled(false);
            this.importButton.setEnabled(false);
            this.deleteButton.setText(Translate.text("delete"));
        } else if (widget == this.importButton) {
            BFileChooser fc = new BFileChooser(BFileChooser.OPEN_FILE, Translate.text("importMetaData"));
            String filename = (String) this.keyChoice.getSelectedValue();
            int cut = filename.lastIndexOf(".");
            if (cut > 0) {
                filename = filename.substring(0, cut);
            }

            filename = filename + ".aox";
            File file = new File(System.getProperty("user.home"), filename);
            fc.setDirectory(file.getParentFile());
            fc.setSelectedFile(file);
            boolean ok = fc.showDialog(parent);
            if (ok) {
                if (this.xlate == null) {
                    this.xlate = new Xlate("aoi", "MetaObject");
                }

                this.valueField.setText("");

                try {
                    file = fc.getSelectedFile();
                    filename = file.getName();
                    InputStreamReader ir = new InputStreamReader(new FileInputStream(file), "UTF-8");
                    String val = (String) this.xlate.copy(ir, "", "MetaData");
                    this.valueField.setText(val);
                } catch (IOException e) {
                    log.atError().setCause(e).log("MetaData.import: {}", e.getMessage());
                    new BStandardDialog("", Translate.text("metaDataLoadError"), BStandardDialog.ERROR).showMessageDialog(parent);
                    return;
                }
            }

            this.saveButton.setEnabled(true);
        } else if (widget == this.exportButton) {
            BFileChooser fc = new BFileChooser(BFileChooser.SAVE_FILE, Translate.text("exportMetaData"));
            String filename = (String) this.keyChoice.getSelectedValue();
            int cut = filename.lastIndexOf(".");
            if (cut > 0) {
                filename = filename.substring(0, cut);
            }

            filename = filename + ".aox";
            File file = new File(System.getProperty("user.home"), filename);
            fc.setDirectory(file.getParentFile());
            fc.setSelectedFile(file);
            boolean ok = fc.showDialog(parent);
            if (ok) {
                if (this.xlate == null) {
                    this.xlate = new Xlate("aoi", "MetaObject");
                }

                OutputStreamWriter ow = null;

                try {
                    file = fc.getSelectedFile();
                    if (file.exists()) {
                        int choice = new BStandardDialog(Translate.text("fileExists"), Translate.text("overwriteFile", file.getName()), BStandardDialog.QUESTION)
                                .showOptionDialog(parent, yesno, yesno[1]);
                        if (choice == 1) {
                            return;
                        }
                    }

                    ow = new OutputStreamWriter(new FileOutputStream(file), "UTF-8");
                    this.xlate.writeHeader(ow, (byte) 1);
                    this.xlate.copy(this.valueField.getText(), ow, "MetaData");
                    ow.flush();
                    return;
                } catch (IOException e) {
                    log.atError().setCause(e).log("MetaData.export: {}", e.getMessage());
                    new BStandardDialog("", Translate.text("metaDataSaveError"), BStandardDialog.ERROR).showMessageDialog(parent);
                    return;
                } finally {
                    try {
                        if (ow != null) {
                            ow.close();
                        }
                    } catch (IOException e) {
                    }
                }
            }
        } else if (widget == this.removeButton) {
            int choice = new BStandardDialog(
                    Translate.text("Confirm"),
                    Translate.text("removeAllMetaData: ") + "\nThis will delete *ALL* metadata from the scene - including render profiles, etc.",
                    BStandardDialog.QUESTION).showOptionDialog(parent, yesno, yesno[1]);
            if (choice == 1) {
                return;
            }

            String sceneName = this.scene.getName();
            if (sceneName != null && sceneName.length() > 0) {
                DataOutputStream dos = null;

                try {
                    File file = new File(System.getProperty("user.home"), sceneName + ".meta");
                    dos = new DataOutputStream(new FileOutputStream(file));
                    this.currMobj.writeToFile(dos, this.scene);
                    dos.flush();
                } catch (IOException e) {
                    log.atError().setCause(e).log("MetaData.export: {}", e.getMessage());
                } finally {
                    try {
                        if (dos != null) {
                            dos.close();
                        }
                    } catch (Exception e) {
                    }
                }
            }

            this.keyChoice.removeAll();
            this.valueField.setText("");
            this.currMobj.remove();
            this.removeButton.setEnabled(false);
        }
    }  // button(widget) end

    public void close() {
        if (this.changed) {
            if (this.currMobj == null) {
                this.currMobj = new MetaObject(this.scene);
            }

            this.currMobj.put("nik777.aoi.MetaData", this.metamap);
        }

        this.dlg.setVisible(false);
        this.dlg.dispose();
        this.scene = null;
    }

    public void processMessage(int msg, Object[] args) {
        try {
            switch (msg) {
                case 0:
                case 1:
                default:
                    break;
                case 2: {
                    HashMap map = new HashMap();
                    Scene scene = ((LayoutWindow) args[0]).getScene();
                    MetaObject mobj = MetaObject.of(scene);
                    if (mobj != null) {
                        mobj.get("test", map);
                        if (map != null) {
                            Object val = map.get("version");
                            if (val == null || !val.toString().equals("0.01")) {
                                log.info("**MetaData.init: version = {}", val);
                            }

                            val = map.get("status");
                            if (val == null || !val.toString().equals("ok")) {
                                log.info("**MetaData.init: status = {}", val);
                            }

                            val = map.get("rev");
                            if (val == null || !val.toString().equals("0.01")) {
                                log.info("**MetaData.init: revision = {}", val);
                            }
                        }
                    }
                    break;
                }
                case 3: {
                    Scene scene = ((LayoutWindow) args[0]).getScene();
                    MetaObject.release(scene);
                }
            }
        } catch (Exception e) {
            log.atError().setCause(e).log("MetaData.processMessage: {}", e.getMessage());
        }
    }

    @SuppressWarnings("unused")
    @PluginRegistry.Exported(id = "nik777.MetaData.get")
    public Object get(Scene scene, String key, Object result) {
        if (scene == null && this.global != null) {
            return this.global.get(key);
        }

        MetaObject mobj = MetaObject.of(scene);
        if (mobj != null) {
            result = mobj.get(key, result);
        }

        return result;
    }

    @SuppressWarnings("unused")
    @PluginRegistry.Exported(id = "nik777.MetaData.put")
    public void put(Scene scene, String key, Object value) {
        if (scene == null) {
            if (this.global != null) {
                this.global = new HashMap(64);
            }

            this.global.put(key, value);
        } else {
            log.info("MetaData.put: {}:{}", key, value);
            MetaObject mobj = MetaObject.of(scene);
            if (mobj == null) {
                mobj = new MetaObject(scene);
            }

            mobj.put(key, value);
        }
    }

    @SuppressWarnings("unused")
    @PluginRegistry.Exported(id = "nik777.MetaData.find")
    public Object find(Scene scene, String key, Object result) {
        MetaObject mobj = MetaObject.of(scene);
        if (mobj != null) {
            result = mobj.find(key, result);
        }

        return result;
    }

    @SuppressWarnings("unused")
    @PluginRegistry.Exported(id = "nik777.MetaData.copy")
    public void copy(Object from, Object to) {
        if (from != null && to != null) {
            Xlate.copy(from, to);
        }
    }
}
