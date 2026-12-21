package pro.flysafe.sms;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;

import androidx.core.content.ContextCompat;

import pro.flysafe.sms.util.Util;

final class LocationResponder implements LocationListener {
    interface Callback {
        void onResult(Location location);
    }

    private final Context context;
    private final LocationManager manager;
    private final Callback callback;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable timeout = () -> complete(null);
    private boolean finished;

    LocationResponder(Context context, Callback callback) {
        this.context = context;
        this.manager = context.getSystemService(LocationManager.class);
        this.callback = callback;
    }

    void start() {
        if (manager != null) {
            boolean precise = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION)
                    == PackageManager.PERMISSION_GRANTED;
            if ((precise && request(LocationManager.GPS_PROVIDER)) || request(LocationManager.NETWORK_PROVIDER)) {
                handler.postDelayed(timeout, 120_000);
                return;
            }
        }
        complete(null);
    }

    private boolean request(String provider) {
        try {
            if (manager.isProviderEnabled(provider)) {
                manager.requestSingleUpdate(provider, this, Looper.getMainLooper());
                return true;
            }
        } catch (IllegalArgumentException | SecurityException e) {
            Util.log("Emergency location provider unavailable: " + provider);
        }
        return false;
    }

    static Location lastKnown(Context context) {
        LocationManager manager = context.getSystemService(LocationManager.class);
        if (manager == null) {
            return null;
        }

        Location latest = null;
        for (String provider : manager.getProviders(true)) {
            if (LocationManager.PASSIVE_PROVIDER.equals(provider)) {
                continue;
            }
            try {
                Location candidate = manager.getLastKnownLocation(provider);
                if (candidate != null && (latest == null
                        || candidate.getElapsedRealtimeNanos() > latest.getElapsedRealtimeNanos())) {
                    latest = candidate;
                }
            } catch (IllegalArgumentException | SecurityException e) {
                Util.log("Cached emergency location unavailable: " + provider);
            }
        }
        return latest;
    }

    private void complete(Location location) {
        if (finished) {
            return;
        }
        cancel();
        callback.onResult(location != null ? location : lastKnown(context));
    }

    void cancel() {
        finished = true;
        handler.removeCallbacks(timeout);
        if (manager != null) {
            try {
                manager.removeUpdates(this);
            } catch (SecurityException e) {
                Util.log("Location permission revoked during emergency request");
            }
        }
    }

    boolean isFinished() {
        return finished;
    }

    @Override
    public void onLocationChanged(Location location) {
        complete(location);
    }

    @Override
    public void onStatusChanged(String provider, int status, Bundle extras) {
    }

    @Override
    public void onProviderEnabled(String provider) {
    }

    @Override
    public void onProviderDisabled(String provider) {
    }
}
