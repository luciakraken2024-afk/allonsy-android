package es.teamkraken.allonsy;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

/** Guarda en el móvil la agenda que manda la app y el registro de avisos ya dados. */
public class Almacen {
    private final SharedPreferences sp;

    public Almacen(Context c) { sp = c.getSharedPreferences("allonsy", Context.MODE_PRIVATE); }

    public JSONObject estado() {
        try { return new JSONObject(sp.getString("estado", "{}")); } catch (Exception e) { return new JSONObject(); }
    }
    public void guardarEstado(String json) { sp.edit().putString("estado", json).apply(); }

    public JSONObject ajustes() {
        JSONObject s = estado().optJSONObject("settings");
        return s != null ? s : new JSONObject();
    }
    /** Tareas de la app más las rutinas que tocan hoy y la app aún no ha creado (por si no se ha abierto). */
    public JSONArray tareas() {
        JSONObject e = estado();
        JSONArray t = e.optJSONArray("tasks");
        JSONArray r = new JSONArray();
        java.util.HashSet<String> ids = new java.util.HashSet<>(), rutHoy = new java.util.HashSet<>();
        String hoy = new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.ROOT).format(new java.util.Date());
        if (t != null) for (int i = 0; i < t.length(); i++) {
            JSONObject x = t.optJSONObject(i); if (x == null) continue;
            ids.add(x.optString("id"));
            if (!esMio(x)) continue;   // los avisos solo son para Lucía y para la familia
            r.put(x);
            if (hoy.equals(x.optString("date")) && !x.optString("rutina").isEmpty()) rutHoy.add(x.optString("rutina"));
        }
        java.util.HashSet<String> hechas = new java.util.HashSet<>();
        JSONArray m = e.optJSONArray("rutMade");
        if (m != null) for (int i = 0; i < m.length(); i++) hechas.add(m.optString(i));
        String[] dias = {"dom", "lun", "mar", "mie", "jue", "vie", "sab"};
        String dow = dias[java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_WEEK) - 1];
        JSONArray rs = e.optJSONArray("routines");
        if (rs != null) for (int i = 0; i < rs.length(); i++) {
            JSONObject ru = rs.optJSONObject(i); if (ru == null || !ru.optBoolean("active", true) || !esMio(ru)) continue;
            JSONArray d = ru.optJSONArray("days"); boolean toca = false;
            if (d != null) for (int j = 0; j < d.length(); j++) if (dow.equals(d.optString(j))) toca = true;
            String rid = ru.optString("id"), id = "r-" + rid + "-" + hoy;
            if (!toca || ids.contains(id) || rutHoy.contains(rid) || hechas.contains(rid + "|" + hoy)) continue;
            try {
                JSONObject v = new JSONObject();
                v.put("id", id); v.put("text", ru.optString("text")); v.put("date", hoy); v.put("time", ru.optString("time", ""));
                v.put("done", false); v.put("rutina", rid);
                r.put(v);
            } catch (Exception ignored) {}
        }
        // Avisos ligados al horario fijo («Mochila de piscina» a las 17:15)
        JSONArray hs = e.optJSONArray("horario");
        if (hs != null) for (int i = 0; i < hs.length(); i++) {
            JSONObject b = hs.optJSONObject(i); if (b == null || !esMio(b)) continue;
            String av = b.optString("aviso", ""), ah = b.optString("avisoHora", ""), bid = b.optString("id");
            if (av.isEmpty() || ah.isEmpty() || !dow.equals(b.optString("dia"))) continue;
            String id = "a-" + bid + "-" + hoy;
            if (ids.contains(id) || hechas.contains("a:" + bid + "|" + hoy)) continue;
            try {
                JSONObject v = new JSONObject();
                v.put("id", id); v.put("text", av); v.put("date", hoy); v.put("time", ah); v.put("done", false);
                r.put(v);
            } catch (Exception ignored) {}
        }
        return r;
    }
    static boolean esMio(JSONObject x) { String q = x.optString("quien", ""); return q.isEmpty() || q.equals("lucia") || q.equals("familia"); }
    public String nombre() { return estado().optString("user", "").trim(); }
    public String titulo() { String t = estado().optString("title", "").trim(); return t.isEmpty() ? "Allons-y" : t; }

    public boolean vozActiva() { return ajustes().optBoolean("voiceOn", true); }
    public boolean hablarSinAuriculares() { return ajustes().optBoolean("speakerToo", false); }

    // Registro de avisos dados hoy (clave -> fecha)
    public boolean dicho(String clave, String hoy) {
        try { return hoy.equals(new JSONObject(sp.getString("dicho", "{}")).optString(clave)); } catch (Exception e) { return false; }
    }
    public void marcar(String clave, String hoy) {
        try {
            JSONObject o = new JSONObject(sp.getString("dicho", "{}"));
            JSONObject n = new JSONObject();
            java.util.Iterator<String> it = o.keys();
            while (it.hasNext()) { String k = it.next(); if (hoy.equals(o.optString(k))) n.put(k, o.optString(k)); }
            n.put(clave, hoy);
            sp.edit().putString("dicho", n.toString()).apply();
        } catch (Exception ignored) {}
    }

    public long ultimoRepaso() { return sp.getLong("ultimoRepaso", 0); }
    public void ultimoRepaso(long t) { sp.edit().putLong("ultimoRepaso", t).apply(); }
    public long ultimoHola() { return sp.getLong("ultimoHola", 0); }
    public void ultimoHola(long t) { sp.edit().putLong("ultimoHola", t).apply(); }

    /** Avisos escritos pendientes de mostrar en la app. */
    public void anotarAviso(String hora, String fecha, String texto) {
        try {
            JSONArray a = new JSONArray(sp.getString("avisos", "[]"));
            JSONObject o = new JSONObject(); o.put("t", hora); o.put("d", fecha); o.put("text", texto);
            a.put(o);
            while (a.length() > 30) a.remove(0);
            sp.edit().putString("avisos", a.toString()).apply();
        } catch (Exception ignored) {}
    }
    public String sacarAvisos() {
        String s = sp.getString("avisos", "[]");
        sp.edit().putString("avisos", "[]").apply();
        return s;
    }
}
