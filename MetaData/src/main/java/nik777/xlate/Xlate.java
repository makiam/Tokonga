package nik777.xlate;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.lang.reflect.Array;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;

public class Xlate {
   protected String namespace;
   protected String elem;
   public static final byte DETAIL_XML_HEADER = 1;
   public static final byte DETAIL_XML_NAMESPACE = 2;
   protected static final String Xlate = "Xlate";
   protected static final String NAME = "name";
   protected static final String VALUE = "value";
   protected static final String TYPE = "type";
   protected static final String ELEMS = "elems";
   protected static final String ID = "id";
   protected static final Class[] sig = new Class[1];
   protected static final Object[] arg = new Object[1];

   public Xlate(String namespace, String elem) {
      this.namespace = namespace;
      this.elem = elem;
   }

   public void writeHeader(Writer xml, byte detail) throws IOException {
      if ((detail & 1) != 0) {
         xml.write("<?xml version=\"1.0\"?>");
      }

      if ((detail & 2) != 0 && this.namespace != null) {
         xml.write("\n<?xmlns Xlate=\"");
         xml.write(this.namespace);
         xml.write("ns://xlate/");
         xml.write(this.namespace);
         xml.write("\" ?>\n");
      }
   }

   public Object copy(Reader xml, Object obj, String container, Map args) throws IOException, IllegalArgumentException {
      XmlStreamParser xmls = new XmlStreamParser();
      xmls.open(xml);
      return this.copy(xmls, obj, container, args);
   }

   public Object copy(XmlStreamParser xml, Object obj, String container, Map args) throws IOException, IllegalArgumentException {
      String val = null;
      String typeName = null;
      int elemCount = -1;
      if (container != null && container.length() > 0) {
         xml.next(2);
         if (!xml.value().equals(container)) {
            throw new RuntimeException("Xlate.copy: XML is not a valid " + container + " definition");
         }

         while (xml.next() == 4) {
            String att = xml.value();
            val = xml.nextValue();
            if (args != null) {
               args.put(att, val);
            }

            if (att.equals("type")) {
               ;
            }

            if (att.equals("elems")) {
               elemCount = Integer.parseInt(val);
            } else {
               xml.next();
            }
         }
      }

      int level = xml.level();
      Map map = null;
      List list = null;
      int[] iarray = null;
      long[] larray = null;
      float[] farray = null;
      double[] darray = null;
      short[] sarray = null;
      byte[] barray = null;
      char[] carray = null;
      boolean[] tfarray = null;
      Object[] oarray = null;
      Class type = obj.getClass();
      Class elemType = type.getComponentType();
      ClassLoader loader = type.getClassLoader();
      if (elemType != null) {
         if (elemType == int.class) {
            iarray = (int[])obj;
         } else if (elemType == long.class) {
            larray = (long[])obj;
         } else if (elemType == float.class) {
            farray = (float[])obj;
         } else if (elemType == double.class) {
            darray = (double[])obj;
         } else if (elemType == short.class) {
            sarray = (short[])obj;
         } else if (elemType == byte.class) {
            barray = (byte[])obj;
         } else if (elemType == char.class) {
            carray = (char[])obj;
         } else if (elemType == boolean.class) {
            tfarray = (boolean[])obj;
         } else {
            oarray = (Object[])obj;
         }
      }

      if (Map.class.isAssignableFrom(type)) {
         map = (Map)obj;
      } else if (List.class.isAssignableFrom(type)) {
         list = (List)obj;
      }

      String name = null;
      String value = null;
      Object subObj = null;
      int index = 0;
      int cut = -1;

      while (true) {
         while (true) {
            if (xml.next() == -1) {
               return obj;
            }

            if (xml.level() < level) {
               return obj;
            }

            if (xml.type() == 2) {
               name = null;
               value = null;
               Class valType = null;
               elemCount = -1;
               subObj = null;
               if (xml.value().equals(this.elem)) {
                  while (xml.next() == 4) {
                     val = xml.value();
                     if (val.equals("name")) {
                        name = xml.nextValue();
                     } else if (val.equals("value")) {
                        value = xml.nextValue();
                     } else if (val.equals("elems")) {
                        elemCount = Integer.parseInt(xml.nextValue());
                     } else if (val.equals("type")) {
                        val = xml.nextValue();

                        try {
                           if (val.indexOf(46) < 0) {
                              if (val.equals("int")) {
                                 valType = int.class;
                              }

                              if (val.equals("long")) {
                                 valType = long.class;
                              }

                              if (val.equals("float")) {
                                 valType = float.class;
                              }

                              if (val.equals("double")) {
                                 valType = double.class;
                              }

                              if (val.equals("byte")) {
                                 valType = byte.class;
                              }

                              if (val.equals("short")) {
                                 valType = short.class;
                              }

                              if (val.equals("char")) {
                                 valType = char.class;
                              }

                              if (val.equals("boolean")) {
                                 valType = boolean.class;
                              }
                           } else if (elemType != null && val.equals(elemType.getName())) {
                              valType = elemType;
                           } else if (loader != null) {
                              valType = loader.loadClass(val);
                           } else {
                              valType = Class.forName(val);
                           }
                        } catch (Exception e) {
                           System.out.println("Error finding type: " + e);
                           valType = Object.class;
                        }
                     } else {
                        xml.next();
                     }
                  }

                  if (elemCount < 0 && (valType == String.class || valType.isPrimitive())) {
                     valType = null;
                  }

                  if (valType == null) {
                     if (value == null) {
                        xml.next(6);
                        value = xml.value();
                     }
                     break;
                  }

                  try {
                     if (valType != Object.class) {
                        if (value != null) {
                           sig[0] = String.class;
                           Constructor ctor = valType.getConstructor(sig);
                           arg[0] = value;
                           subObj = ctor.newInstance(arg);
                        } else {
                           if (elemCount >= 0) {
                              subObj = Array.newInstance(valType, elemCount);
                           } else {
                              subObj = valType.newInstance();
                           }

                           this.copy(xml, subObj, null, null);
                        }
                        break;
                     }

                     if (obj != null) {
                        if (elemType != null) {
                           subObj = oarray[index++];
                        } else {
                           subObj = obj;
                        }

                        this.copy(xml, subObj, null, null);
                     } else {
                        System.out.println("Obj is null and cannot create");
                     }
                  } catch (Exception e) {
                     System.out.println("Xlate.read: error creating subObj: " + e);
                  }
               }
            }
         }

         try {
            if (type == String.class) {
               return value != null ? value : subObj.toString();
            }

            if (name != null) {
               if (map != null) {
                  map.put(name, subObj != null ? subObj : value);
               } else {
                  set(obj, name, subObj != null ? subObj : value);
               }
            } else if (iarray != null) {
               iarray[index++] = Integer.parseInt(value);
            } else if (larray != null) {
               larray[index++] = Long.parseLong(value);
            } else if (farray != null) {
               farray[index++] = Float.parseFloat(value);
            } else if (darray != null) {
               darray[index++] = Double.parseDouble(value);
            } else if (sarray != null) {
               sarray[index++] = Short.parseShort(value);
            } else if (barray != null) {
               barray[index++] = Byte.parseByte(value);
            } else if (carray != null) {
               carray[index++] = value.charAt(0);
            } else if (tfarray != null) {
               tfarray[index++] = value.equalsIgnoreCase("true");
            } else if (oarray != null) {
               oarray[index++] = subObj != null ? subObj : value;
            } else if (List.class.isAssignableFrom(type)) {
               list.add(subObj != null ? subObj : value);
            }
         } catch (IllegalArgumentException e) {
            System.out.println("Xlate.read: error: " + e);
         } catch (Exception e) {
            System.out.println("Xlate.read: error: " + e);
         }
      }
   }

   public void copy(Object obj, Writer xml, String container, Map args) throws IOException, IllegalArgumentException {
      if (container != null && container.length() > 0) {
         xml.write("\n<");
         xml.write(container);
         if (args != null && args.size() > 0) {
            xml.write(" ");

            for (Entry entry : args.entrySet()) {
               xml.write((String)entry.getKey());
               xml.write("='");
               xml.write((String)entry.getValue());
               xml.write("' ");
            }
         }

         xml.write(">\n");
      }

      if (obj == null) {
         if (container != null && container.length() > 0) {
            xml.write("\n</");
            xml.write(container);
            xml.write(">\n");
         }
      } else {
         Class type = obj.getClass();
         Class valType = type.getComponentType();
         Map map = null;
         List list = null;
         Iterator iter = null;
         Object it = null;
         Field[] fields = null;
         int[] iarray = null;
         long[] larray = null;
         float[] farray = null;
         double[] darray = null;
         short[] sarray = null;
         byte[] barray = null;
         char[] carray = null;
         boolean[] tfarray = null;
         Object[] oarray = null;
         int maxval;
         if (valType != null) {
            if (valType == int.class) {
               iarray = (int[])obj;
               maxval = iarray.length;
            } else if (valType == long.class) {
               larray = (long[])obj;
               maxval = larray.length;
            } else if (valType == long.class) {
               larray = (long[])obj;
               maxval = larray.length;
            } else if (valType == float.class) {
               farray = (float[])obj;
               maxval = farray.length;
            } else if (valType == double.class) {
               darray = (double[])obj;
               maxval = darray.length;
            } else if (valType == short.class) {
               sarray = (short[])obj;
               maxval = sarray.length;
            } else if (valType == byte.class) {
               barray = (byte[])obj;
               maxval = barray.length;
            } else if (valType == char.class) {
               carray = (char[])obj;
               maxval = carray.length;
            } else if (valType == boolean.class) {
               tfarray = (boolean[])obj;
               maxval = tfarray.length;
            } else {
               oarray = (Object[])obj;
               maxval = oarray.length;
            }
         } else if (type == String.class) {
            maxval = 1;
         } else if (Map.class.isAssignableFrom(type)) {
            map = (Map)obj;
            iter = map.entrySet().iterator();
            maxval = map.size();
         } else if (List.class.isAssignableFrom(type)) {
            list = (List)obj;
            iter = list.iterator();
            maxval = list.size();
         } else {
            fields = type.getFields();
            maxval = fields.length;
         }

         String name = null;
         Object val = null;
         Entry entry = null;

         for (int x = 0; x < maxval; x++) {
            name = null;
            if (iarray != null) {
               val = String.valueOf(iarray[x]);
            } else if (larray != null) {
               val = String.valueOf(larray[x]);
            } else if (farray != null) {
               val = String.valueOf(farray[x]);
            } else if (darray != null) {
               val = String.valueOf(darray[x]);
            } else if (sarray != null) {
               val = String.valueOf(sarray[x]);
            } else if (barray != null) {
               val = String.valueOf(barray[x]);
            } else if (carray != null) {
               val = String.valueOf(carray[x]);
            } else if (tfarray != null) {
               val = String.valueOf(tfarray[x]);
            } else if (oarray != null) {
               val = oarray[x];
            } else if (type == String.class) {
               valType = String.class;
               val = new String(obj.toString());
            } else if (iter != null) {
               if (!iter.hasNext()) {
                  break;
               }

               if (map != null) {
                  entry = (Entry)iter.next();
                  name = entry.getKey().toString();
                  val = entry.getValue();
               } else if (list != null) {
                  name = null;
                  val = iter.next();
               }

               valType = val != null ? val.getClass() : Object.class;
               if (Number.class.isAssignableFrom(valType) || valType == Boolean.class) {
                  val = val.toString();
               }
            } else {
               name = fields[x].getName();
               val = get(obj, name);
            }

            if (val == obj) {
               System.out.println("Xlate: loop detected: val=" + val);
               return;
            }

            xml.write("\n\t<");
            xml.write(this.elem);
            xml.write(" ");
            if (name != null && name.length() > 0) {
               xml.write("name");
               xml.write("='");
               xml.write(name);
               xml.write("' ");
            }

            if (val != null && !(val instanceof String)) {
               type = val.getClass();
               valType = type.getComponentType();
               xml.write("type");
               xml.write("='");
               if (valType != null) {
                  xml.write(valType.getName());
                  xml.write("' ");
                  xml.write("elems");
                  xml.write("='");
                  xml.write(String.valueOf(Array.getLength(val)));
               } else {
                  xml.write(type.getName());
               }

               xml.write("'>\n");
               this.copy(val, xml, null, null);
               xml.write("\n\t</");
               xml.write(this.elem);
               xml.write(">");
            } else {
               xml.write("type");
               xml.write("='");
               xml.write(valType != null ? valType.getName() : String.class.getName());
               xml.write("' ");
               String sval = val != null ? (String)val : "";
               if (val != null && sval.length() != 0 && valType == String.class) {
                  xml.write(">\n\t");
                  xml.write(sval);
                  xml.write("\n\t</");
                  xml.write(this.elem);
                  xml.write(">");
               } else {
                  xml.write("value");
                  xml.write("='");
                  if (val != null) {
                     xml.write(sval);
                  }

                  xml.write("' />");
               }
            }
         }

         if (container != null && container.length() > 0) {
            xml.write("\n</");
            xml.write(container);
            xml.write(">");
         }

         xml.flush();
      }
   }

   public static void copy(Map values, Object obj) throws IllegalArgumentException {
      String name = null;
      Object value = null;
      Entry entry = null;

      for (Entry var8 : values.entrySet()) {
         name = (String)var8.getKey();
         value = var8.getValue();
         if (name != null && value != null) {
            set(obj, name, value);
         }
      }
   }

   public static Map copy(Object obj, Map values) throws IllegalArgumentException {
      if (values == null) {
         values = new HashMap(32);
      }

      Class type = obj.getClass();
      Field[] fields = type.getFields();
      int maxfield = fields.length;
      String name = null;

      for (int x = 0; x < maxfield; x++) {
         name = fields[x].getName();
         values.put(name, getObject(obj, name));
      }

      return values;
   }

   public static void copy(Object from, Object to) throws IllegalArgumentException {
      Class type = from.getClass();
      Field[] fields = type.getFields();
      int maxfield = fields.length;
      String name = null;
      Object value = null;

      for (int x = 0; x < maxfield; x++) {
         name = fields[x].getName();
         value = getObject(from, name);
         if (value != null) {
            set(to, name, value);
         }
      }
   }

   public static void set(Object obj, String name, Object value) throws IllegalArgumentException {
      Class type = obj.getClass();
      Class valType = value.getClass();
      Class cast = null;
      Constructor ctor = null;

      try {
         Field field = null;
         int x = 0;
         int y = name.indexOf(46);
         int max = name.length();

         do {
            try {
               field = type.getField(name.substring(x, y));
               x = y + 1;
               y = name.indexOf(46, x);
               if (y > 0) {
                  obj = field.get(obj);
                  type = obj.getClass();
               }
            } catch (Exception e) {
               x = y + 1;
               y = name.indexOf(46, x);
            }

            if (y < 0) {
               y = max;
            }
         } while (x < max);

         if (field != null) {
            cast = field.getType();
            if (valType == String.class) {
               if (cast == String.class) {
                  field.set(obj, value);
                  return;
               }

               String strVal = value.toString();
               if (cast == int.class) {
                  field.setInt(obj, Integer.parseInt(strVal));
                  return;
               }

               if (cast == boolean.class) {
                  field.setBoolean(obj, strVal.equalsIgnoreCase("true"));
                  return;
               }

               if (cast == float.class) {
                  field.setFloat(obj, Float.parseFloat(strVal));
                  return;
               }

               if (cast == long.class) {
                  field.setLong(obj, Long.parseLong(strVal));
                  return;
               }

               if (cast == double.class) {
                  field.setDouble(obj, Double.parseDouble(strVal));
                  return;
               }

               if (cast == byte.class) {
                  field.setByte(obj, Byte.parseByte(strVal));
                  return;
               }

               if (cast == char.class) {
                  field.setChar(obj, strVal.charAt(0));
                  return;
               }

               if (cast == short.class) {
                  field.setShort(obj, Short.parseShort(strVal));
                  return;
               }
            }

            try {
               field.set(obj, value);
               return;
            } catch (Exception e) {
               if (cast.isPrimitive()) {
                  if (cast == int.class) {
                     cast = Integer.class;
                  } else if (cast == long.class) {
                     cast = Long.class;
                  } else if (cast == float.class) {
                     cast = Float.class;
                  } else if (cast == double.class) {
                     cast = Double.class;
                  } else if (cast == byte.class) {
                     cast = Byte.class;
                  } else if (cast == short.class) {
                     cast = Short.class;
                  } else if (cast == char.class) {
                     cast = Character.class;
                  } else if (cast == boolean.class) {
                     cast = Boolean.class;
                  }
               }

               sig[0] = valType;

               try {
                  ctor = cast.getConstructor(sig);
               } catch (Exception e1) {
               }

               if (ctor == null) {
                  sig[0] = String.class;

                  try {
                     ctor = cast.getConstructor(sig);
                     value = value.toString();
                  } catch (Exception e1) {
                  }
               }

               if (ctor != null) {
                  arg[0] = value;
                  field.set(obj, ctor.newInstance(arg));
                  return;
               }
            }
         }
      } catch (Exception e) {
         System.out.println("Xlate.set (field): " + e);
      }

      try {
         Method[] method = type.getMethods();
         int maxmethod = method.length;
         Method set = null;
         int cut = name.lastIndexOf(46);
         name = "set" + (cut > 0 ? name.substring(cut + 1) : name);

         for (int x = 0; x < maxmethod; x++) {
            if (name.equalsIgnoreCase(method[x].getName()) && method[x].getParameterTypes().length == 1) {
               set = method[x];
               break;
            }
         }

         if (set != null) {
            cast = set.getParameterTypes()[0];
            if (valType == String.class) {
               String strValue = (String)value;
               if (cast == String.class) {
                  arg[0] = value;
               } else if (cast == int.class) {
                  arg[0] = Integer.valueOf(strValue);
               } else if (cast == boolean.class) {
                  arg[0] = strValue.equalsIgnoreCase("true");
               } else if (cast == float.class) {
                  arg[0] = Float.valueOf(strValue);
               } else if (cast == long.class) {
                  arg[0] = Long.valueOf(strValue);
               } else if (cast == double.class) {
                  arg[0] = Double.valueOf(strValue);
               } else if (cast == byte.class) {
                  arg[0] = Byte.valueOf(strValue);
               } else if (cast == char.class) {
                  arg[0] = Character.valueOf(strValue.charAt(0));
               } else if (cast == short.class) {
                  arg[0] = Short.valueOf(strValue);
               } else {
                  sig[0] = String.class;
                  ctor = cast.getConstructor(sig);
                  if (ctor != null) {
                     arg[0] = value;
                     arg[0] = ctor.newInstance(arg);
                  }
               }
            } else if (cast.isAssignableFrom(valType)) {
               arg[0] = value;
            }

            if (arg[0] == null) {
               sig[0] = valType;
               ctor = cast.getConstructor(sig);
               if (ctor != null) {
                  arg[0] = value;
                  arg[0] = ctor.newInstance(arg);
               }
            }

            if (arg[0] != null) {
               set.invoke(obj, arg);
               return;
            }
         }
      } catch (Exception e) {
      }

      throw new IllegalArgumentException("Xlate.set: cannot set a value for " + name);
   }

   public static Object get(Object obj, String name) throws IllegalArgumentException {
      Class type = obj.getClass();
      if (name == null) {
         return !Number.class.isAssignableFrom(type) && type != Boolean.class ? obj : obj.toString();
      }

      try {
         Field field = type.getField(name);
         Class valType = field.getType();
         if (valType == String.class) {
            return (String)field.get(obj);
         } else if (valType == int.class) {
            return String.valueOf(field.getInt(obj));
         } else if (valType == boolean.class) {
            return String.valueOf(field.getBoolean(obj));
         } else if (valType == float.class) {
            return String.valueOf(field.getFloat(obj));
         } else if (valType == long.class) {
            return String.valueOf(field.getLong(obj));
         } else if (valType == double.class) {
            return String.valueOf(field.getDouble(obj));
         } else if (valType == byte.class) {
            return String.valueOf(field.getByte(obj));
         } else if (valType == char.class) {
            return String.valueOf(field.getChar(obj));
         } else if (valType == short.class) {
            return String.valueOf(field.getShort(obj));
         } else {
            return Number.class.isAssignableFrom(valType) ? field.get(obj).toString() : field.get(obj);
         }
      } catch (Exception e) {
         return getObject(obj, name);
      }
   }

   public static Object getObject(Object obj, String name) throws IllegalArgumentException {
      Class type = obj.getClass();

      try {
         Field field = type.getField(name);
         return field.get(obj);
      } catch (Exception e) {
         Method[] methods = type.getMethods();
         int maxmethod = methods.length;
         Method get = null;
         name = "get" + name;

         try {
            for (int x = 0; x < maxmethod; x++) {
               get = methods[x];
               if (get.getName().equalsIgnoreCase(name) && get.getParameterTypes().length == 0) {
                  return get.invoke(obj, null);
               }
            }
         } catch (Exception ex) {
         }

         throw new IllegalArgumentException("Xlate.get: cannot get value for " + name);
      }
   }

   public static String getString(Object obj, String name) throws IllegalArgumentException {
      return get(obj, name).toString();
   }
}
