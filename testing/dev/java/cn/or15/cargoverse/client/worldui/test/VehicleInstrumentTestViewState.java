package cn.or15.cargoverse.client.worldui.test;

import cn.or15.cargoverse.client.gui.instrument.Compass;
import cn.or15.cargoverse.client.worldui.WorldUiViewState;

/** Fixture-only readings; missing attitude/speed are nonfinite, missing course is bow-aligned. */
public record VehicleInstrumentTestViewState(long revision, long animationKey,
                                            Compass.Orientation compassOrientation,
                                            double rollDegrees, double pitchDegrees,
                                            double verticalSpeed, double trackDeviationDegrees) implements WorldUiViewState {}
