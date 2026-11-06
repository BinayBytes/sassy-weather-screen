package tv.sassyweather;

import android.app.Activity;
import android.os.Bundle;
import android.view.WindowManager;
import android.view.View;

/** The screensaver as an ordinary screen, from Settings > Preview: the shell can't start a dream without root. */
public class PreviewActivity extends Activity {

    private WeatherScene scene;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                | View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        setContentView(R.layout.dream_weather);
        scene = new WeatherScene(this, getWindow().getDecorView());
    }

    @Override
    protected void onStart() {
        super.onStart();
        scene.start();
    }

    @Override
    protected void onStop() {
        scene.stop();
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        scene.destroy();
        super.onDestroy();
    }
}
