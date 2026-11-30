package com.franvi.gymlog;

import android.app.Application;
import android.os.Build;
import android.util.Log;
import android.webkit.WebSettings;
import android.webkit.WebView;

/**
 * Application class que desactiva Force Dark EN STATIC INITIALIZER
 * ANTES de que se cargue CUALQUIER clase (incluyendo BridgeActivity/WebView).
 * 
 * El static initializer se ejecuta cuando la clase se carga por primera vez,
 * que es ANTES de Application.onCreate() y MUCHO ANTES de cualquier Activity.onCreate().
 */
public class GymLogApplication extends Application {

    private static final String TAG = "GymLogApplication";

    // ===== STATIC INITIALIZER: Se ejecuta AL CARGAR LA CLASE =====
    // Esto ocurre ANTES de Application.onCreate(), Activity.onCreate(), TODO.
    static {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                // Forzar carga de la clase WebView
                Class<?> webViewClass = Class.forName("android.webkit.WebView");
                
                // Llamar a setForceDark global via reflexión - método público en API 29+
                java.lang.reflect.Method method = webViewClass.getMethod("setForceDark", int.class);
                method.invoke(null, WebSettings.FORCE_DARK_OFF);
                
                Log.i(TAG, "Force Dark DESACTIVADO globalmente via static initializer (public API)");
            } catch (NoSuchMethodException e) {
                // Fallback: método privado via reflexión
                try {
                    Class<?> webViewClass = Class.forName("android.webkit.WebView");
                    java.lang.reflect.Method method = webViewClass.getDeclaredMethod("setForceDark", int.class);
                    method.setAccessible(true);
                    method.invoke(null, WebSettings.FORCE_DARK_OFF);
                    Log.i(TAG, "Force Dark DESACTIVADO globalmente via static initializer (reflexión)");
                } catch (Exception e2) {
                    Log.e(TAG, "Error desactivando Force Dark en static initializer: " + e2.getMessage());
                }
            } catch (Exception e) {
                Log.e(TAG, "Error desactivando Force Dark en static initializer: " + e.getMessage());
            }
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        // Refuerzo adicional en onCreate por si acaso
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                java.lang.reflect.Method method = WebView.class.getMethod("setForceDark", int.class);
                method.invoke(null, WebSettings.FORCE_DARK_OFF);
                Log.i(TAG, "Force Dark reforzado en Application.onCreate()");
            } catch (Exception e) {
                Log.w(TAG, "No se pudo reforzar Force Dark en onCreate: " + e.getMessage());
            }
        }
    }
}