/* Copyright (C) 2024-2026 by Maksim Khramov

   This program is free software; you can redistribute it and/or modify it under the
   terms of the GNU General Public License as published by the Free Software
   Foundation; either version 2 of the License, or (at your option) any later version.

   This program is distributed in the hope that it will be useful, but WITHOUT ANY
   WARRANTY; without even the implied warranty of MERCHANTABILITY or FITNESS FOR A
   PARTICULAR PURPOSE.  See the GNU General Public License for more details. */

package artofillusion;


import groovy.lang.Closure;
import groovy.lang.GroovyShell;
import groovy.lang.Script;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.codehaus.groovy.control.CompilerConfiguration;
import org.codehaus.groovy.control.customizers.ImportCustomizer;
import org.codehaus.groovy.runtime.MethodClosure;

import java.util.Arrays;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class AppShell {

  private static GroovyShell shell;

  public static GroovyShell getShell() {
    if (shell == null) {
      CompilerConfiguration config = new CompilerConfiguration();
      config.setScriptBaseClass(AppSceneScript.class.getName());
      ImportCustomizer ic = new ImportCustomizer();
      ic.addStarImports("artofillusion.");
      ic.addStarImports("artofillusion.image.");
      ic.addStarImports("artofillusion.material.");
      ic.addStarImports("artofillusion.math.");
      ic.addStarImports("artofillusion.object.");
      ic.addStarImports("artofillusion.script.");
      ic.addStarImports("artofillusion.texture.");
      ic.addStarImports("artofillusion.procedural.");
      ic.addStarImports("artofillusion.ui.");
      ic.addStarImports("buoy.event.");
      ic.addStarImports("buoy.widget.");
      config.addCompilationCustomizers(ic);
      shell = new GroovyShell(config);
    }
    return shell;
  }

  public static abstract class AppSceneScript extends Script {

    private LayoutWindow window;

    public LayoutWindow getWindow() {
      return window;
    }

    public void setWindow(LayoutWindow window) {
      this.window = window;
    }

    public Scene getScene() {
      return getWindow().getScene();
    }

    public double getTime() {
      return getScene().getTime();
    }

    public void setTime(double time) {
      window.setTime(time);
    }

    public void undo() {
      window.undoCommand();
    }

    public void redo() {
      window.redoCommand();
    }

    public AppSceneScript() {
      super();
    }

  }


}
