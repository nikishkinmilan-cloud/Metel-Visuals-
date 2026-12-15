package cloud.nikishkinmilan.metelvisuals.util;

/**
 * Frame-rate independent eased value toward a 0..1 target. Exponential
 * approach keeps motion smooth at any tick rate without accumulating error.
 */
public final class Animation {
    private final float speed;
    private float value;
    private float target;

    public Animation(float speed) {
        this.speed = speed;
    }

    public void setTarget(float target) {
        this.target = target;
    }

    public void update(float deltaSeconds) {
        float blend = 1.0f - (float) Math.exp(-speed * deltaSeconds);
        value += (target - value) * blend;
        if (Math.abs(target - value) < 0.001f) {
            value = target;
        }
    }

    public float value() {
        return value;
    }
}
