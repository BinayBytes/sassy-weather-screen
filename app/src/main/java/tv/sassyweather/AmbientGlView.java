package tv.sassyweather;

import android.content.Context;
import android.opengl.GLES20;
import android.opengl.GLSurfaceView;
import android.os.SystemClock;
import android.util.AttributeSet;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.Random;

/** GPU procedural ambient wallpaper: luminous SDF waves, curated palette fades and day/night comfort. */
public final class AmbientGlView extends GLSurfaceView {
    public AmbientGlView(Context context, AttributeSet attrs) {
        super(context, attrs);
        setEGLContextClientVersion(2);
        setPreserveEGLContextOnPause(true);
        setRenderer(new Renderer(context.getApplicationContext()));
        setRenderMode(GLSurfaceView.RENDERMODE_CONTINUOUSLY);
    }

    private static final class Renderer implements GLSurfaceView.Renderer {
        private static final float[] QUAD = {-1f,-1f, 1f,-1f, -1f,1f, 1f,1f};
        private static final float[][] PALETTES = {
                { .02f,.18f,.51f,  .28f,.19f,.93f,  .61f,.04f,.81f,  .96f,.36f,.53f,  1f,.61f,.32f },
                { .02f,.07f,.30f,  .20f,.15f,.66f,  .51f,.39f,.86f,  .90f,.35f,.58f,  1f,.63f,.60f },
                { .00f,.24f,.36f,  .02f,.37f,.75f,  .35f,.13f,.70f,  .88f,.35f,.68f,  1f,.68f,.70f },
                { .03f,.13f,.52f,  .27f,.12f,.72f,  .57f,.16f,.65f,  .93f,.33f,.56f,  1f,.67f,.49f },
                { .01f,.05f,.20f,  .30f,.32f,.82f,  .61f,.16f,.75f,  .90f,.34f,.56f,  1f,.62f,.40f }
        };
        // The shader runs at mediump (16-bit on Mali), so the clock must stay small. Every sine term repeats every
        // 10*pi in t*.045, so wrapping there is seamless: 10*pi/.045 seconds.
        private static final float TIME_WRAP = (float) (10d * Math.PI / .045d);
        private static final String VERTEX = "attribute vec2 a; varying vec2 v; void main(){v=a*.5+.5;gl_Position=vec4(a,0.,1.);}";
        private static final String FRAGMENT =
                "precision mediump float; varying vec2 v; uniform float t,i; uniform vec3 c0,c1,c2,c3,c4;" +
                "float ridge(float d,float width){return exp(-pow(d/width,2.));}" +
                "void main(){vec2 p=vec2(v.x,1.-v.y); float q=t*.045;" +
                // Three wide SDF-like organic boundaries: cyan lower-left, violet centre and coral right.
                "float a=.72-.29*sin(p.x*1.62+q)+.024*sin(p.x*12.-q);" +
                "float b=.86-.11*sin(p.x*3.1-q*.8)+.028*sin(p.x*10.+q);" +
                "float c=.73-.38*exp(-pow((p.x-.84)/.34,2.))+.018*sin(p.x*9.+q);" +
                "vec3 col=mix(c0,c2,smoothstep(.16,.66,p.x)); col=mix(col,c4,smoothstep(.64,1.,p.x));" +
                "float blue=exp(-dot(p-vec2(.03,.78),p-vec2(.03,.78))*6.); col=mix(col,vec3(.02,.70,1.),blue*.92);" +
                "float violet=exp(-dot(p-vec2(.53,.47),p-vec2(.53,.47))*4.5); col=mix(col,c2,violet*.54);" +
                "float coral=exp(-dot(p-vec2(.98,.55),p-vec2(.98,.55))*6.); col=mix(col,c4,coral*.88);" +
                "float fa=smoothstep(a-.08,a+.16,p.y); float fb=smoothstep(b-.11,b+.12,p.y); float fc=smoothstep(c-.10,c+.15,p.y);" +
                "col=mix(col,mix(vec3(.02,.58,.96),c2,p.x),fa*.42); col=mix(col,mix(c2,c3,p.x),fb*.32); col=mix(col,mix(c3,c4,p.x),fc*.52);" +
                // Broad Gaussian illumination, deliberately not a hard or white contour stroke.
                "float glow=ridge(p.y-a,.060)*(.22+.27*(1.-p.x))+ridge(p.y-b,.075)*.12+ridge(p.y-c,.072)*(.15+.18*p.x);" +
                "col+=mix(vec3(.14,.72,1.),c4,p.x)*glow*.42; col*=i; gl_FragColor=vec4(pow(max(col,0.),vec3(.95)),1.);}";
        private final Context context;
        private final FloatBuffer quad;
        private final Random random = new Random();
        private int program, position, time, intensity, lastPalette, nextPalette;
        private final int[] colors = new int[5];
        private long launched, lastFrame, lastPaletteSlot = -1L;
        private float currentIntensity = 1f;

        Renderer(Context context) {
            this.context = context;
            quad = ByteBuffer.allocateDirect(QUAD.length * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
            quad.put(QUAD).position(0); lastPalette = random.nextInt(PALETTES.length); chooseNext();
            for (int k=0;k<5;k++) colors[k] = -1;
        }
        @Override public void onSurfaceCreated(javax.microedition.khronos.opengles.GL10 gl, javax.microedition.khronos.egl.EGLConfig config) {
            program = link(shader(GLES20.GL_VERTEX_SHADER, VERTEX), shader(GLES20.GL_FRAGMENT_SHADER, FRAGMENT));
            position = GLES20.glGetAttribLocation(program, "a"); time = GLES20.glGetUniformLocation(program, "t"); intensity = GLES20.glGetUniformLocation(program, "i");
            for (int k=0;k<5;k++) colors[k] = GLES20.glGetUniformLocation(program, "c"+k);
            launched = SystemClock.elapsedRealtime();
            currentIntensity = targetIntensity(DashboardPrefs.resolvedMode(context)) * DashboardPrefs.intensity(context);
            GLES20.glDisable(GLES20.GL_DEPTH_TEST);
        }
        @Override public void onSurfaceChanged(javax.microedition.khronos.opengles.GL10 gl, int width, int height) { GLES20.glViewport(0,0,width,height); }
        @Override public void onDrawFrame(javax.microedition.khronos.opengles.GL10 gl) {
            long now = SystemClock.elapsedRealtime(); String mode = DashboardPrefs.resolvedMode(context);
            boolean sleep = DashboardPrefs.SLEEP.equals(mode);
            // Sleep draws about 12 frames a second: wait out the rest of the interval, then still draw and swap.
            if (sleep) { long wait = 80L - (now - lastFrame); if (wait > 0) { try { Thread.sleep(wait); } catch (InterruptedException ignored) { } now = SystemClock.elapsedRealtime(); } }
            long dt = now - lastFrame; lastFrame = now;
            float target = targetIntensity(mode) * DashboardPrefs.intensity(context);
            // A mode change fades over about four seconds, however long the dream has been running.
            currentIntensity += (target-currentIntensity)*Math.min(1f, dt/4_000f);
            long elapsed = now - launched, slot = elapsed / 25_000L;
            float paletteTime = elapsed % 25_000L;
            boolean randomPalettes = DashboardPrefs.get(context).getBoolean(DashboardPrefs.RANDOM, true);
            if (!randomPalettes) {
                lastPalette = nextPalette = DashboardPrefs.get(context).getInt("palette", 0) % PALETTES.length;
            } else if (slot != lastPaletteSlot) {
                if (lastPaletteSlot >= 0) lastPalette = nextPalette;
                chooseNext(); lastPaletteSlot = slot;
            }
            float fade = randomPalettes ? Math.min(1f,paletteTime/8_000f) : 0f;
            float speed = DashboardPrefs.get(context).getBoolean(DashboardPrefs.ANIMATION, true) ? DashboardPrefs.speed(context) : 0f;
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT); GLES20.glUseProgram(program);
            GLES20.glUniform1f(time,((now-launched)/1000f*speed) % TIME_WRAP); GLES20.glUniform1f(intensity,currentIntensity);
            for(int k=0;k<5;k++){float[] a=PALETTES[lastPalette], b=PALETTES[nextPalette]; GLES20.glUniform3f(colors[k],a[k*3]+(b[k*3]-a[k*3])*fade,a[k*3+1]+(b[k*3+1]-a[k*3+1])*fade,a[k*3+2]+(b[k*3+2]-a[k*3+2])*fade);}
            GLES20.glEnableVertexAttribArray(position); GLES20.glVertexAttribPointer(position,2,GLES20.GL_FLOAT,false,0,quad); GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP,0,4); GLES20.glDisableVertexAttribArray(position);
        }
        private void chooseNext(){int pick; do {pick=random.nextInt(PALETTES.length);} while(pick==lastPalette); nextPalette=pick;}
        private static float targetIntensity(String m){if(DashboardPrefs.EVENING.equals(m))return .55f; if(DashboardPrefs.NIGHT.equals(m))return .18f; if(DashboardPrefs.SLEEP.equals(m))return .025f; return 1f;}
        private static int shader(int type,String source){int s=GLES20.glCreateShader(type);GLES20.glShaderSource(s,source);GLES20.glCompileShader(s);return s;}
        private static int link(int a,int b){int p=GLES20.glCreateProgram();GLES20.glAttachShader(p,a);GLES20.glAttachShader(p,b);GLES20.glLinkProgram(p);return p;}
    }
}
