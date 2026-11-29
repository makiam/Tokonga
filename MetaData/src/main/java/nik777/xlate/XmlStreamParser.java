/* Copyright (C) 2006-2007 by Nik Trevallyn-Jones
   Changes copyright (C) 2026 by Maksim Khramov

   This program is free software; you can redistribute it and/or modify it under the
   terms of the GNU General Public License as published by the Free Software
   Foundation; either version 2 of the License, or (at your option) any later version.

   This program is distributed in the hope that it will be useful, but WITHOUT ANY
   WARRANTY; without even the implied warranty of MERCHANTABILITY or FITNESS FOR A
   PARTICULAR PURPOSE.  See the GNU General Public License for more details. */

package nik777.xlate;

import java.io.*;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public class XmlStreamParser {
    protected Reader in;
    protected StreamTokenizer parser;
    protected StringBuffer sbuff;
    protected String value;
    protected int type = -1;
    protected int level = 0;
    protected String endMatch = null;
    protected Map<String, String> entities = new HashMap<>(20);
    protected HashMap namespaces = null;
    public static final int NONE = -1;
    public static final int CLOSE = 0;
    public static final int HEADER = 1;
    public static final int ELEMENT = 2;
    public static final int END = 3;
    public static final int ATTRIBUTE = 4;
    public static final int VALUE = 5;
    public static final int CONTENT = 6;
    public static final int CDATA = 7;
    public static final int COMMENT = 8;
    public static final int INSTRUCTION = 9;
    public static final int META = 10;
    private static final String openEntity = "&{";
    private static final String closeEntity = ";}";
    private static final String openHeader = "xml";
    private static final String nameSpace = "xmlns:";
    private static final char namespaceDelim = ':';
    private static final String ENCODING_TAG = "encoding";
    private static final String nameAtt = "name";
    private static final String defaultAtt = "default";
    private static final String localeAtt = "locale";
    private static final String selectAtt = "select";
    private static final String delimStr = "<>/!?\"'";
    private static final String whiteStr = "\t\r\n =";
    private static final char[] delimiters = "<>/!?\"'".toCharArray();
    private static final char[] whitespace = "\t\r\n =".toCharArray();
    private static final char[] entityDelim = "&{;}".toCharArray();
    private static final String[] quote = new String[]{"\"", "'"};
    private static final String quotes = quote[0] + quote[1];
    private static final String[] delims = new String[11];

    public XmlStreamParser() {
        if (delims[0] == null) {
            delims[0] = "";
            delims[1] = "?";
            delims[2] = "";
            delims[3] = "";
            delims[4] = "";
            delims[5] = "";
            delims[6] = "<";
            delims[7] = "]]";
            delims[8] = "--";
            delims[9] = "?>";
            delims[10] = ">";
        }

        this.addEntity("&lt;", "<");
        this.addEntity("&gt;", ">");
        this.addEntity("&quot;", "\"");
        this.addEntity("&nbsp;", " ");
        this.addEntity("&amp;", "&");
        this.addEntity("&tab;", "\t");
        this.addEntity("&nl;", "\n");
        this.addEntity("&cr;", "\r");
        this.addEntity("&crnl;", "\r\n");
    }

    public void open(InputStream data, String encoding) throws IOException {
        if (encoding == null || encoding.length() == 0) {
            encoding = "UTF-8";
        }

        this.open(new InputStreamReader(data, encoding));
    }

    public void open(Reader data) throws IOException {
        this.in = data;
        this.parser = new StreamTokenizer(this.in);
        this.parser.resetSyntax();
        this.parser.wordChars(0, 65535);

        for (int x = 0; x < whitespace.length; x++) {
            this.parser.whitespaceChars(whitespace[x], whitespace[x]);
        }

        for (int x = 0; x < delimiters.length; x++) {
            this.parser.ordinaryChar(delimiters[x]);
        }

        this.sbuff = new StringBuffer(100);
        this.level = 0;
        this.type = 0;
        this.value = null;
    }

    public void close() throws IOException {
        this.in = null;
        this.value = null;
    }

    public void addEntity(String name, String value) {
        name = name.trim();
        if (XmlStreamParser.openEntity.indexOf(name.charAt(0)) < 0) {
            name = '{' + name + '}';
        }

        this.entities.put(name, value);
    }

    public String getNamespace(String name) {
        return this.namespaces != null ? (String) this.namespaces.get(name) : null;
    }

    public int type() {
        return this.type;
    }

    public int level() {
        return this.level;
    }

    public boolean ready() throws IOException {
        return this.value != null || this.in.ready();
    }

    public int next() throws IOException {
        this.value = null;
        if (this.endMatch != null) {
            this.parser.ordinaryChar(this.endMatch.charAt(0));
            int len = this.endMatch.length();

            for (int x = 0; x < len; x++) {
                if (this.parser.ttype != this.endMatch.charAt(x)) {
                    x = -1;
                }

                if (x < len - 1 || this.type != 6) {
                    this.parser.nextToken();
                }
            }

            if (this.type == 6 || this.type == 7 || this.type == 5) {
                this.parser.pushBack();
            } else if (this.type != 8 && this.type != 9) {
                this.parser.nextToken();
            }

            this.endMatch = null;
            if (this.type != 5 && this.type != 6) {
                this.type = 0;
                return this.type;
            }
        }

        this.parser.nextToken();
        switch (this.parser.ttype) {
            case -3:
                switch (this.type) {
                    case 0:
                    case 9:
                        this.type = 6;
                        this.endMatch = delims[this.type == 0 ? 6 : this.type];
                        return this.type;
                    case 1:
                    case 2:
                    case 5:
                        if (this.parser.sval.startsWith("xmlns:")) {
                            String name = this.parser.sval.substring("xmlns:".length());
                            this.parser.nextToken();
                            if (this.namespaces == null) {
                                this.namespaces = new HashMap(10);
                            }

                            this.namespaces.put(name, this.resolve(this.parser.ttype));
                            return this.next();
                        }

                        if (this.parser.sval.equals(XmlStreamParser.ENCODING_TAG)) {
                            this.parser.nextToken();
                            return this.next();
                        }

                        this.type = 4;
                        return this.type;
                    case 3:
                        return this.type;
                    case 4:
                    case 6:
                    case 7:
                    case 8:
                    default:
                        throw new RuntimeException("xml syntax error: missing delimiter: " + this.context());
                }
            case -1:
                this.type = -1;
                return this.type;
            case 34:
            case 39:
                if (this.type != 4) {
                    throw new RuntimeException("xml syntax error: unexpected quote:" + this.context());
                }

                this.endMatch = quote[quotes.indexOf(this.parser.ttype)];
                this.type = 5;
                break;
            case 47:
                this.type = 3;
                break;
            case 60:
                this.level++;
                switch (this.parser.nextToken()) {
                    case 33:
                        this.parser.ordinaryChar(45);
                        this.parser.ordinaryChar(91);
                        switch (this.parser.nextToken()) {
                            case 45:
                                if (this.parser.nextToken() != 45) {
                                    throw new RuntimeException("xml syntax error: <!-" + this.context());
                                }

                                this.type = 8;
                                break;
                            case 91:
                                if (this.parser.nextToken() != -3 || !this.parser.sval.equals("CDATA") || this.parser.nextToken() != 91) {
                                    throw new RuntimeException("xml syntax error: <!" + this.context());
                                }

                                this.type = 7;
                                break;
                            default:
                                if (this.parser.nextToken() != -3) {
                                    throw new RuntimeException("xml syntax error: <!" + this.context());
                                }

                                this.parser.pushBack();
                                this.type = 10;
                        }

                        this.parser.wordChars(45, 45);
                        this.parser.wordChars(91, 91);
                        this.endMatch = delims[this.type];
                        return this.type;
                    case 47:
                        this.type = 3;
                        this.level--;
                        return this.type;
                    case 63:
                        if (this.parser.nextToken() != -3) {
                            throw new RuntimeException("xml syntax error: <?" + this.context());
                        }

                        if (this.parser.sval.equals("xml")) {
                            this.type = 1;
                        } else {
                            this.type = 9;
                        }

                        return this.type;
                    default:
                        this.type = 2;
                        return this.type;
                }
            case 62:
                if (this.type == 3 || this.type == 8 || this.type == 7 || this.type == 9) {
                    this.level--;
                }

                this.type = 0;
                break;
            case 63:
                if (this.parser.nextToken() != 62) {
                    throw new RuntimeException("xml syntax error: not an end tag: " + this.context());
                }

                this.type = 0;
                this.level--;
                break;
            default:
                throw new RuntimeException("xml syntax error: missing delimiter: " + this.context());
        }

        return this.type;
    }

    public boolean next(int nextType) throws IOException {
        while (this.type != -1) {
            if (nextType == 6 && this.type == 0) {
                if (this.parser.nextToken() != -3) {
                    this.parser.pushBack();
                    return false;
                }

                this.parser.pushBack();
            }

            if (this.next() == nextType) {
                break;
            }
        }

        return this.type == nextType;
    }

    public String nextValue() throws IOException {
        this.next();
        return this.value();
    }

    public String snippet(int startType, int stopType) throws IOException {
        int target = startType == 4 ? 2 : startType;
        if (startType != -1 && target != this.type) {
            this.next(target);
        }

        if (this.type == -1) {
            return "";
        }

        String result;
        result = "";
        label62:
        switch (startType) {
            case -1:
                if (this.value != null) {
                    result = this.value;
                }

                switch (stopType) {
                    case -1:
                        result = result + this.text(">", 0);
                        break;
                    case 0:
                        result = result + this.text("", this.level);
                        break;
                    default:
                        result = result + this.text(delims[6], this.level);
                }
            case 0:
            case 1:
            case 5:
            default:
                break;
            case 2:
                String tag = this.value();
                result = tag + this.text("", this.level);
                switch (stopType) {
                    case -1:
                        result = "<" + result + this.text(">", 0);
                        break label62;
                    case 0:
                        result = "<" + result + (this.parser.ttype == 47 ? "/>\n" : ">\n");
                    case 1:
                    case 2:
                    default:
                        break label62;
                    case 3:
                        if (this.parser.ttype == 62) {
                            result = "<" + result + this.text("</" + tag + ">", this.level) + "</" + tag + ">\n";
                        } else {
                            result = "<" + result + "/>";
                        }
                        break label62;
                }
            case 3:
                result = this.value();
                if (result.length() > 0) {
                    result = "</" + result + ">";
                } else {
                    result = "/>";
                }

                this.next();
                if (stopType == -1) {
                    result = result + this.text(">", 0);
                } else if (stopType != 0) {
                    result = result + this.text(delims[6], this.level);
                }
                break;
            case 4:
                switch (stopType) {
                    case -1:
                    case 0:
                    case 3:
                        result = this.text("", this.level);
                    case 1:
                    case 2:
                    default:
                        break label62;
                    case 4:
                        result = this.text("=", this.level);
                        break label62;
                    case 5:
                        result = this.text("=", this.level) + this.text(" ", this.level);
                        break label62;
                }
            case 6:
            case 7:
            case 8:
            case 9:
                result = this.text(delims[this.type], this.level);
        }

        this.type = stopType == -1 ? 0 : stopType;
        this.endMatch = null;
        this.value = null;
        return result;
    }

    public String value() throws IOException {
        if (this.value != null) {
            return this.value;
        }

        switch (this.type) {
            case 0 -> this.value = "";
            case 1, 2, 3, 4, 9 -> {
                String result = "";
                int pos = -1;
                if (this.parser.ttype != -3 && this.parser.nextToken() != -3) {
                    if (this.type != 3 || this.parser.ttype != 62) {
                        throw new RuntimeException("xml syntax error: missing value");
                    }

                    this.parser.pushBack();
                    this.value = "";
                }

                if (this.value == null) {
                    result = this.parser.sval;
                    pos = result.indexOf(58);
                    if (pos <= 0 || this.namespaces == null) {
                        this.value = result;
                    }
                }

                if (this.value == null) {
                    String prefix = result.substring(0, pos);
                    String ns = (String) this.namespaces.get(prefix);
                    this.value = ns != null && !ns.isEmpty() ? ns + result.substring(pos) : result;
                }
            }
            case 7, 8 -> {
                for (char delimiter : delimiters) {
                    this.parser.wordChars(delimiter, delimiter);
                }

                String result = this.text(this.endMatch, this.level);

                for (char delimiter : delimiters) {
                    this.parser.ordinaryChar(delimiter);
                }

                this.endMatch = null;
                this.value = result;
            }
            default -> this.value = this.resolve(this.type);
        }

        return this.value;
    }

    public long longValue() throws IOException {
        if (this.type != 5 && this.type != 6) {
            throw new RuntimeException("longValue: current token is not a VALUE");
        } else {
            return Long.parseLong(this.value());
        }
    }

    public double doubleValue() throws IOException {
        if (this.type != 5 && this.type != 6) {
            throw new RuntimeException("doubleValue: current token is not a VALUE");
        } else {
            return Double.parseDouble(this.value());
        }
    }

    public String context() {
        return this.parser.ttype == -3
                ? " context (" + this.type + "): ~" + this.parser.sval + "~"
                : " context (" + this.type + "): ~" + (char) this.parser.ttype + "~";
    }

    public static void select(XmlStreamParser xml, String namespace, String select) throws IOException {
        String nameStr = "name";
        String defaultStr = "default";
        String selectStr = "select";
        String matchStr = select != null && select.length() > 0 ? select : Locale.getDefault().getLanguage();
        if (namespace != null && namespace.length() > 0) {
            if (namespace.charAt(namespace.length() - 1) != ':') {
                namespace = namespace + ':';
            }

            nameStr = namespace + "name";
            defaultStr = namespace + "default";
            selectStr = namespace + "select";
        }

        String name = null;
        String value = null;
        String dflt = null;
        boolean matchAll = false;

        try {
            while (xml.next() == 4) {
                if (name != null && xml.value().equals(matchStr)) {
                    xml.addEntity(name, xml.nextValue());
                    return;
                }

                if (matchAll && (namespace == null || !xml.value().startsWith(namespace))) {
                    name = xml.value();
                    xml.addEntity(name, xml.nextValue());
                } else if (xml.value().equals(nameStr)) {
                    name = xml.nextValue();
                } else if (!xml.value().equals(selectStr)) {
                    if (xml.value().equals(defaultStr)) {
                        dflt = xml.nextValue();
                    } else {
                        xml.next();
                        xml.next();
                    }
                } else {
                    if (!xml.nextValue().equals(matchStr)) {
                        return;
                    }

                    matchAll = true;
                }
            }

            if (name != null && dflt != null) {
                xml.addEntity(name, dflt);
            }
        } finally {
            if (xml.type() != 0) {
                xml.next(0);
            }
        }
    }

    protected String text(String ematch, int elevel) throws IOException {
        int len = ematch.length();

        for (int x = 0; x < whitespace.length; x++) {
            this.parser.ordinaryChars(whitespace[x], whitespace[x]);
            this.parser.wordChars(whitespace[x], whitespace[x]);
        }

        for (int var8 = 0; var8 < quotes.length(); var8++) {
            this.parser.quoteChar(quotes.charAt(var8));
        }

        String termString = "";
        if (len > 0) {
            for (int var9 = 0; var9 < len; var9++) {
                this.parser.ordinaryChar(ematch.charAt(var9));
            }

            termString = ematch.substring(1);
        }

        this.sbuff.setLength(0);
        if (this.type == 6 && this.parser.ttype == -3) {
            this.sbuff.append(this.parser.sval);
        }

        boolean matchStart = false;

        for (int var10 = 0; len == 0 || var10 < len; var10++) {
            this.parser.nextToken();
            if ("\t\r\n =".indexOf(this.parser.ttype) >= 0) {
                this.sbuff.append((char) this.parser.ttype);
            } else {
                if (this.parser.ttype == -1) {
                    break;
                }

                if (var10 < len && this.parser.ttype == ematch.charAt(var10)) {
                    matchStart = true;
                }

                if (len == 0 || this.parser.ttype != ematch.charAt(var10)) {
                    if (len > 0) {
                        if (this.parser.ttype == -3 && this.parser.sval.startsWith(termString)) {
                            break;
                        }

                        if (var10 > 0) {
                            this.sbuff.append(ematch.substring(0, var10));
                        }
                    }

                    if (len == 0 && "</>".indexOf(this.parser.ttype) >= 0) {
                        break;
                    }

                    if (quotes.indexOf(this.parser.ttype) >= 0) {
                        this.sbuff.append((char) this.parser.ttype);
                        this.sbuff.append(this.parser.sval);
                        this.sbuff.append((char) this.parser.ttype);
                    } else if (this.parser.ttype == -3) {
                        this.sbuff.append(this.parser.sval);
                    } else {
                        this.sbuff.append((char) this.parser.ttype);
                    }

                    var10 = -1;
                }
            }
        }

        for (int var11 = 0; var11 < len; var11++) {
            char c = ematch.charAt(var11);
            if ("<>/!?\"'".indexOf(c) < 0) {
                this.parser.wordChars(c, c);
            }
        }

        if ("<>/!?\"'".indexOf(this.parser.ttype) >= 0) {
            this.parser.pushBack();
        }

        for (int var12 = 0; var12 < quotes.length(); var12++) {
            this.parser.ordinaryChar(quotes.charAt(var12));
        }

        for (int var13 = 0; var13 < whitespace.length; var13++) {
            this.parser.whitespaceChars(whitespace[var13], whitespace[var13]);
        }

        return this.sbuff.toString();
    }

    protected String resolve(int ltype) throws IOException {
        char delim = '\u0000';
        this.sbuff.setLength(0);

        for (int x = 0; x < whitespace.length; x++) {
            this.parser.ordinaryChar(whitespace[x]);
            this.parser.wordChars(whitespace[x], whitespace[x]);
        }

        for (int x = 0; x < entityDelim.length; x++) {
            this.parser.ordinaryChar(entityDelim[x]);
        }

        switch (ltype) {
            case 5:
                delim = (char) this.parser.ttype;
                this.parser.ordinaryChar(9);
                this.parser.ordinaryChar(13);
                this.parser.ordinaryChar(10);
                this.parser.nextToken();
                break;
            case 6:
                delim = delims[6].charAt(0);
                if (this.parser.ttype == -3) {
                    this.sbuff.append(this.parser.sval);
                    this.parser.nextToken();
                }
                break;
            default:
                delim = (char) ltype;
                this.parser.nextToken();
        }

        String match = null;
        String enty = null;

        while (this.parser.ttype != delim) {
            switch (this.parser.ttype) {
                case -3:
                    this.sbuff.append(this.parser.sval);
                    break;
                case -1:
                    throw new RuntimeException("xml syntax error: EOF before end of token: " + this.context());
                case 9:
                case 10:
                case 13:
                    this.sbuff.append(' ');
                    break;
                case 38:
                case 123:
                    char c = (char) this.parser.ttype;
                    if (this.parser.nextToken() == -3) {
                        match = c + this.parser.sval;
                        c = (char) this.parser.nextToken();
                        if (XmlStreamParser.closeEntity.indexOf(c) >= 0) {
                            match = match + c;
                            enty = (String) this.entities.get(match);
                            this.sbuff.append(enty != null ? enty : match);
                        } else {
                            this.sbuff.append(match).append(c);
                        }
                    } else {
                        this.sbuff.append(c);
                    }
                    break;
                default:
                    this.sbuff.append((char) this.parser.ttype);
            }

            this.parser.nextToken();
        }

        if (ltype == 6) {
            this.parser.pushBack();
        }

        this.endMatch = null;

        for (int x = 0; x < whitespace.length; x++) {
            this.parser.whitespaceChars(whitespace[x], whitespace[x]);
        }

        for (int x = 0; x < entityDelim.length; x++) {
            this.parser.wordChars(entityDelim[x], entityDelim[x]);
        }

        String result = this.sbuff.toString();
        if (ltype == 6) {
            result = result.trim();
        }

        return result;
    }
}
