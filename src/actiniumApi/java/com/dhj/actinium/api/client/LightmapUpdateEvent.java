package com.dhj.actinium.api.client;

public abstract class LightmapUpdateEvent {
    public abstract int[] getColors();

    public abstract float getPartialTicks();

    public abstract float getTorchFlicker();

    public abstract float getBossTint();
}
