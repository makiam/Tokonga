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
import artofillusion.animation.Keyframe;
import artofillusion.material.Material;
import artofillusion.material.MaterialMapping;
import artofillusion.math.BoundingBox;
import artofillusion.math.CoordinateSystem;
import artofillusion.math.Vec3;
import artofillusion.object.Object3D;
import artofillusion.object.ObjectInfo;
import artofillusion.texture.ParameterValue;
import artofillusion.texture.Texture;
import artofillusion.texture.TextureMapping;


import java.io.*;
import java.util.*;
import java.util.Map.Entry;

import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import nik777.xlate.Xlate;
import nik777.xlate.XmlStreamParser;

@Slf4j
public class MetaObject extends Object3D {

    protected static Map<Scene, MetaObject> extent = new HashMap<>();
    protected static Xlate xlate;
    protected static WireframeMesh mesh = null;
    @Getter
    private static BoundingBox bounds = new BoundingBox(-0.25, 0.25, -0.25, 0.25, 0.0, 0.0);
    protected HashMap src;
    protected HashMap values;
    protected LayoutWindow layout;
    protected Scene theScene;

    public static MetaObject of(Scene scene) {
        return scene == null ? null : extent.get(scene);
    }

    public static void release(Scene scene) {
       extent.remove(scene);
    }

    public MetaObject(Scene scene) {
        if (scene == null) {
            return;
        }
        this.theScene = scene;
        extent.putIfAbsent(scene, this);

        ObjectInfo info = new ObjectInfo(this, new CoordinateSystem(new Vec3(0.0, 0.0, 0.0), Vec3.vz(), Vec3.vy()), "Meta Data");
        info.setVisible(false);
        scene.addObject(info, null);
    }

    public void put(String name, Object data) {
        if (this.values == null) {
            this.values = new HashMap(64);
        }

        if (data == null) {
            this.values.remove(name);
        } else {
            this.values.put(name, data);
        }

        if (this.src != null) {
            this.src.remove(name);
        }

        if (this.layout == null) {
            for (var window : ArtOfIllusion.getWindows()) {
                if (window instanceof LayoutWindow view && view.getScene() == this.theScene) {
                    log.info("Matching LayoutWindow found");
                    this.layout = view;
                    break;
                }
            }
        }

        if (this.layout == null) {
            log.info("MetaObject.put: no layout found for {}", this.theScene);
        } else {
            this.layout.setModified();
        }
    }

    public Object get(String name, Object obj) {
        Object result = this.values.get(name);
        if (result != null) {
            return result;
        }

        if (this.src != null && obj != null) {
            String xml = (String) this.src.get(name);
            if (xml != null && xml.length() != 0) {
                result = obj;

                try {
                    StringReader in = new StringReader(xml.toString());
                    if (xlate == null) {
                        xlate = new Xlate("aoi", "MetaValue");
                    }

                    result = xlate.copy(in, result, null);
                } catch (IOException | IllegalArgumentException e) {
                    log.atError().setCause(e).log("MetaObject.get: {}", e.getMessage());
                }

                if (result != null) {
                    this.values.put(name, result);
                    this.src.remove(name);
                }

                return result;
            } else {
                return null;
            }
        } else {
            return null;
        }
    }

    public Object find(String match, Object result) {
        String pref = null;
        String suff = null;
        int wild = match.indexOf(".*");
        if (wild > 0) {
            pref = match.substring(0, wild);
            if (wild < match.length() - 2) {
                suff = match.substring(wild + 2, match.length() - 1);
            }
        } else if (match.endsWith(".")) {
            pref = match;
        } else {
            pref = match + '.';
        }

        ArrayList list = new ArrayList(64);

        for (String key : this.values.keySet()) {
            if (key.startsWith(pref) && (suff == null || key.endsWith(suff))) {
                list.add(key);
            }
        }

        for (String key : this.src.keySet()) {
            if (key.startsWith(pref) && (suff == null || key.endsWith(suff))) {
                list.add(key);
            }
        }

        if (list.size() <= 0) {
            return null;
        }

        if (result == null) {
            return list;
        }

        String err = "";

        try {
            Class type = result.getClass();
            if (type.isArray()) {
                return list.toArray((Object[]) result);
            }

            if (result instanceof Collection) {
                ((Collection) result).addAll(list);
                return result;
            }
        } catch (Exception e) {
            err = e.toString();
            log.atError().setCause(e).log("MetaObject.find: Error casting list to result: {}", e.getMessage());
        }

        throw new RuntimeException("MetaObject.find: cannot cast list to result: " + err);
    }

    public Set getEntries() {
        Set entries = new HashSet();
        if (this.src.size() > 0) {
            entries.addAll(this.src.entrySet());
        }

        if (this.values.size() > 0) {
            entries.addAll(this.values.entrySet());
        }

        return entries;
    }

    public void remove() {
        if (this.theScene != null) {
            this.put("test", null);
            this.values.clear();
            this.src.clear();
            extent.remove(this.theScene);
            int max = this.theScene.getNumObjects();

            for (int i = 0; i < max; i++) {
                ObjectInfo info = this.theScene.getObject(i);
                if (info.object == this) {
                    this.layout.removeObject(i, null);
                    break;
                }
            }
        }
    }

    public Object3D duplicate() {
        return new MetaObject(null);
    }

    public void copyObject(Object3D obj) {
    }

    public void setSize(double xsize, double ysize, double zsize) {
    }

    public boolean canSetTexture() {
        return false;
    }

    public boolean canSetMaterial() {
        return false;
    }

    public void setTexture(Texture tex, TextureMapping map) {
    }

    public void setMaterial(Material mat, MaterialMapping map) {
    }

    public void setParameters(TextureParameter[] param) {
    }

    public void setParameterValues(ParameterValue[] val) {
    }

    public void setParameterValue(TextureParameter param, ParameterValue val) {
    }

    public boolean supportsParameterType(Class type) {
        return false;
    }

    public WireframeMesh getWireframeMesh() {
        if (mesh != null) {
            return mesh;
        }

        Vec3[] vert = new Vec3[24];
        int[] from = new int[24];
        int[] to = new int[24];
        double[] sin = new double[8];
        double[] cos = new double[8];

        for (int i = 0; i < 8; i++) {
            sin[i] = Math.sin(i * 2.0 * Math.PI / 8.0);
            cos[i] = Math.cos(i * 2.0 * Math.PI / 8.0);
        }

        vert[0] = new Vec3(-0.1, 0.1, 0.0);
        vert[1] = new Vec3(0.1, 0.1, 0.0);
        vert[2] = new Vec3(0.1, -0.1, 0.0);
        vert[3] = new Vec3(-0.1, -0.1, 0.0);
        from[0] = 0;
        to[0] = 1;
        from[1] = 1;
        to[1] = 2;
        from[2] = 2;
        to[2] = 3;
        from[3] = 3;
        to[3] = 0;

        for (int var7 = 0; var7 < 8; var7++) {
            vert[4 + var7] = new Vec3(0.1 * cos[var7], 0.1 * sin[var7], 0.0);
            from[4 + var7] = 4 + var7;
            to[4 + var7] = 4 + (var7 + 1) % 8;
        }

        mesh = new WireframeMesh(vert, from, to);
        return mesh;
    }

    public void writeToFile(DataOutputStream out, Scene theScene) throws IOException {
        if (extent == null) {
            extent = new HashMap(16);
        }

        if (xlate == null) {
            xlate = new Xlate("aoi", "MetaValue");
        }

        if (this == extent.get(theScene)) {
            log.info("MetaObject: writing to file...");

            super.writeToFile(out, theScene);
            OutputStreamWriter wout = new OutputStreamWriter(out, "UTF-8");
            wout.write("<MetaData>\n");
            Entry entry = null;
            if (this.src != null) {
                for (Entry var6 : this.src.entrySet()) {
                    wout.write("\n<MetaObject name='");
                    wout.write((String) var6.getKey());
                    wout.write("'>\n");
                    wout.write((String) var6.getValue());
                    wout.write("\n</MetaObject>");
                }
            }

            if (this.values != null) {
                for (Entry var7 : this.values.entrySet()) {
                    wout.write("\n<MetaObject name='");
                    wout.write((String) var7.getKey());
                    wout.write("'>\n");
                    xlate.copy(var7.getValue(), wout, null);
                    wout.write("\n</MetaObject>");
                }
            }

            wout.write("\n</MetaData>");
            wout.flush();
        }
    }

    public MetaObject(DataInputStream in, Scene theScene) throws IOException {
        super(in, theScene);
        this.theScene = theScene;
        if (extent == null) {
            extent = new HashMap(16);
        }

        if (!extent.containsKey(theScene)) {
            extent.put(theScene, this);
            log.info("MetaObject: reading from file...");

            this.values = new HashMap(32);
            this.src = new HashMap(32);
            XmlStreamParser xml = new XmlStreamParser();
            xml.open(in, "UTF-8");
            String name = null;
            StringBuffer result = new StringBuffer();

            while (xml.next(2)) {
                name = xml.value();
                if (name.equals("MetaObject")) {
                    result.setLength(0);
                    name = null;

                    while (xml.next() == 4) {
                        if (xml.value().equals("name")) {
                            name = xml.nextValue();
                            break;
                        }
                    }

                    while (name != null) {
                        String snippet;
                        if (xml.type() == 0 && xml.next() == 3) {
                            if (xml.value().equals("MetaObject")) {
                                break;
                            }

                            snippet = xml.snippet(3, 0);
                        } else {
                            snippet = xml.snippet(2, 3);
                            xml.next(0);
                        }

                        result.append(snippet);
                    }

                    if (name != null) {
                        this.src.put(name, result.toString());
                    }
                } else {
                    xml.next(0);
                }
            }
        }
    }

    public Keyframe getPoseKeyframe() {
        return null;
    }

    public void applyPoseKeyframe(Keyframe k) {
    }

    public Object3D getPosableObject() {
        return null;
    }
}
