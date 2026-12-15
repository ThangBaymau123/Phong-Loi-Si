package vn.raeke.pls;

import net.minecraft.util.math.MathHelper;
import org.joml.Vector3f;

/**
 * Span-wise wing deformation. Dynamics run in game ticks. A parallel set of
 * cross sections transports the skin and the lightning anchors at frame rate.
 * Coordinates are shoulder-local, +Y down the body and +Z out of the back.
 */
final class WingRig {
    private static final float TAU=(float)(2*Math.PI);
    private static final int SECTIONS=64;
    private static float sin(float a) { return MathHelper.sin(a); }
    private static float cos(float a) { return MathHelper.cos(a); }
    private static float mix(float a,float b,float t) { return a+(b-a)*t; }
    private static float ramp(float a,float b,float x) {
        float t=Math.clamp((x-a)/(b-a),0f,1f);
        return t*t*(3-2*t);
    }

    // A damped chain: the shoulder starts the power stroke, the outer joints
    // follow under load. Velocities survive a change from hover to fast flight.
    private static final class Joint {
        float previous,angle,velocity;
        void step(float target,float stiffness,float damping) {
            previous=angle;
            for (int j=0;j<4;j++) {
                velocity+=.25f*((target-angle)*stiffness-damping*velocity);
                angle+=.25f*velocity;
            }
        }
        float read(float t) { return mix(previous,angle,t); }
    }

    private static final class Arm {
        final Joint shoulder=new Joint(), elbow=new Joint(), wrist=new Joint(), tip=new Joint();
        final Joint twist=new Joint(), fold=new Joint();
        final Section[] frames=new Section[SECTIONS+1];
        Arm() { for (int i=0;i<=SECTIONS;i++) frames[i]=new Section(); }

        void step(float effort,float load,float phase,float steer) {
            float theta=phase+.245f*sin(phase)+.04f*steer;
            float drive=cos(theta)*effort;
            shoulder.step(drive+steer,.83f,1.26f);
            elbow.step(shoulder.angle*.91f+drive*.14f,.65f,1.03f);
            wrist.step(elbow.angle*.92f+.08f*drive,.45f,.79f);
            tip.step(wrist.angle,.36f,.66f);
            // On the recovery stroke the elbow draws in and the feather fan feathers sideways.
            fold.step(Math.max(0,elbow.velocity)*2.9f+.12f*load,.49f,1.02f);
            twist.step((shoulder.angle-tip.angle)*.41f+.18f*load,.42f,.87f);
        }
    }

    private static final class Section {
        final Vector3f center=new Vector3f();
        final Vector3f along=new Vector3f();
        final Vector3f chord=new Vector3f();
        final Vector3f normal=new Vector3f();
        float camber, ripple, spine;
        void orient(float elevation,float sweep,float twist) {
            float a=cos(elevation),b=sin(elevation),c=cos(sweep),d=sin(sweep);
            float e=cos(twist),g=sin(twist);
            along.set(a*c,-b,a*d);
            chord.set(b*c*e-d*g,a*e,b*d*e+c*g);
            normal.set(-d*e-b*c*g,-a*g,c*e-b*d*g);
        }
    }

    private final Arm left=new Arm(),right=new Arm();
    private float phase,load,effort,clock,previousClock;
    private int beat;
    private boolean flying;
    private float rest,raise,launch,braking;
    private float rootBob,prevBob;

    /** Return true at the instant the leading edge accelerates down through mid-stroke. */
    boolean tick(boolean active,float glide,float climb,float speed,float bank) {
        previousClock=clock;
        clock+=.109f;
        float climbPower=Math.clamp(climb*1.6f,-1f,1f);
        float brake=Math.clamp((.8f-speed)*glide,0f,1f);
        float force=Math.clamp(.45f*climbPower+.57f*brake+.18f*Math.abs(bank)/40f,-.42f,.67f);
        load+=(force-load)*.23f;
        if (active && !flying) {
            phase=-.91f;
            beat=0;
        }
        flying=active;
        float was=phase;
        float rate=mix(.306f,.257f,glide)+.087f*load+.014f*sin(clock*.58f);
        phase+=rate;
        if (phase>=TAU) { phase-=TAU; beat++; }
        // A fast glide gets a rest between groups of strokes. Climbing overrides the rest.
        float coast=(beat%4==2 || beat%4==3) ? glide : 0;
        float drive=(1-.86f*coast)*(1+load)*(.96f+.055f*cos(clock));
        if (climbPower>.22f) drive=Math.max(drive,1.04f);
        if (climbPower<-.32f) drive*=.31f;
        effort+=((active ? drive : 0)-effort)*.23f;
        float differential=active ? Math.clamp(bank/43f,-1f,1f)*.23f : 0;
        left.step(effort,load,phase-.018f,differential);
        right.step(effort,load,phase+.018f,-differential);
        prevBob=rootBob;
        rootBob=-(left.elbow.angle+right.elbow.angle)*.026f*(1-glide*.65f);
        return active && was<1.36f && phase>=1.36f && effort>.39f;
    }

    float volume() { return Math.clamp(effort*.30f,.14f,.43f); }
    float recoil(float partial) { return mix(prevBob,rootBob,partial); }

    void prepare(float partial,float air,float glide,float reveal,Landing transition) {
        raise=transition.lift(partial);
        launch=transition.kick(partial);
        braking=transition.flare(partial);
        rest=mix(previousClock,clock,partial);
        build(left,partial,air,glide,reveal,-1);
        build(right,partial,air,glide,reveal,1);
    }

    private void build(Arm arm,float delta,float air,float glide,float reveal,int side) {
        float root=arm.shoulder.read(delta),elbow=arm.elbow.read(delta);
        float wrist=arm.wrist.read(delta),tip=arm.tip.read(delta);
        float recovery=arm.fold.read(delta),torsion=arm.twist.read(delta);
        float width=(2.23f+.16f*air)*(.49f+.51f*reveal);
        float reach=width/SECTIONS;
        float breathing=sin(rest*.73f+side*.10f);
        for(int i=0;i<=SECTIONS;i++) {
            Section s=arm.frames[i];
            float u=(float)i/SECTIONS;
            float outer=ramp(.37f,.98f,u);
            float stroke=mix(root,elbow,ramp(.09f,.43f,u));
            stroke=mix(stroke,wrist,ramp(.40f,.76f,u));
            stroke=mix(stroke,tip,ramp(.72f,1,u));
            float flex=elbow-wrist;
            float idle=.24f+.035f*breathing+.035f*sin(rest*.81f-2.1f*u);
            float hover=.46f+.62f*outer+(.46f+.16f*outer)*stroke-.30f*flex*outer;
            float cruise=.125f+.16f*outer-.31f*recovery*outer+.115f*stroke;
            float elevation=mix(idle,mix(hover,cruise,glide),air);
            float sweep=mix(.41f+.035f*breathing,
                    mix(.145f+.23f*stroke+.35f*outer*recovery,
                        .15f+(.30f+.31f*ramp(.08f,.59f,u))*stroke-.36f*outer*flex,glide),air);
            float twist=air*(-.27f*glide+torsion*(.18f+.83f*outer)+.30f*recovery*outer);
            // Fan out for final approach. The inner wing leads on push-off.
            elevation=mix(elevation,.83f+.22f*outer-.35f*braking,raise);
            elevation-=launch*(.55f-.29f*outer);
            sweep=mix(sweep,.18f+.24f*outer-.31f*braking,raise)+.25f*launch*outer;
            twist+=braking*(.46f-.21f*outer)-.24f*launch;
            // Staged opening. The wrist stays tucked until the elbow clears the body.
            float open=ramp(.33f*u,.64f+.36f*u,reveal);
            elevation=mix(-1.10f+outer*.58f,elevation,open)+.22f*sin(open*3.14159f);
            sweep=mix(.43f+.71f*outer,sweep,open);
            s.orient(elevation,sweep,twist*open);
            s.spine=.10f*u+.83f*u*u*u*u;
            s.camber=(.042f+.072f*air+.042f*stroke)*ramp(.08f,.36f,u)*(1-.62f*outer);
            s.ripple=outer*air*(.013f+.018f*Math.abs(tip-wrist))*sin(rest*4.3f-5.4f*u+side*.31f);
            if (i==0) s.center.zero();
            else {
                Section prev=arm.frames[i-1];
                float across=.5f*(s.spine-prev.spine);
                // Integrate bone lengths instead of rotating every vertex about the same pivot.
                s.center.set(prev.center).fma(.5f*reach,prev.along).fma(.5f*reach,s.along)
                        .fma(across,prev.chord).fma(across,s.chord);
            }
        }
    }

    Vector3f locate(Vector3f out,float x,float y,float z) {
        return skin(out,null,x,y,z,0,0,0);
    }
    Vector3f skin(Vector3f out,Vector3f normal,float x,float y,float z,float nx,float ny,float nz) {
        int sign=x<0?-1:1;
        float t=Math.min(SECTIONS,Math.abs(x)*2*SECTIONS);
        int i=Math.min(SECTIONS-1,(int)t);
        Section[] frames=(sign<0?left:right).frames;
        Section a=frames[i],b=frames[i+1];
        float f=t-i;
        float dy=(.111f-y)*4.40f-mix(a.spine,b.spine,f);
        float bend=mix(a.camber,b.camber,f);
        float ripple=mix(a.ripple,b.ripple,f);
        float dz=-z*4.45f-bend*dy*dy*2.8f+ripple*ramp(-.2f,.42f,dy);
        out.set(a.center).lerp(b.center,f).fma((1-f)*dy,a.chord).fma(f*dy,b.chord)
                .fma((1-f)*dz,a.normal).fma(f*dz,b.normal);
        out.x*=sign;
        if (normal!=null) {
            float cx=nx*sign,cy=-ny-5.6f*dy*bend*nz,cz=-nz;
            normal.set(a.along).lerp(b.along,f).mul(cx)
                .fma((1-f)*cy,a.chord).fma(f*cy,b.chord).fma((1-f)*cz,a.normal).fma(f*cz,b.normal);
            normal.x*=sign;
        }
        return out;
    }
}
