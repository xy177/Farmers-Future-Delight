package com.dhj.actinium.api.client;

public abstract class FogSetupEvent {
    public abstract int getFogMode();

    public abstract float getPartialTicks();

    public abstract float getFarPlaneDistance();
}
