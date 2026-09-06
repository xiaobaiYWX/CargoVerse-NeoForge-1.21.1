package cn.or15.cargoverse.client.worldui.terminal;

import cn.or15.cargoverse.client.worldui.WorldUiViewState;

/** Presentation data shown by the registration terminal's instruments. */
public record LicenseRegistrationTerminalViewState(long revision,
    String displayName, boolean tradePointBound,
    int selectedFunction, boolean insideFunction,
    int functionPage, boolean registrationAlreadyRegistered,
    boolean registrationComplete, String registrationLicenseType,
    String registrationIssuingAuthority, boolean cancellationComplete,
    boolean starterContainerUnregistered, boolean starterContainerClaimed,
    boolean starterContainerRejected, String starterContainerDisplayName,
    int starterContainerCapacity, double starterContainerEmptyMass,
    long animationKey) implements WorldUiViewState {
    public LicenseRegistrationTerminalViewState {
        displayName = displayName == null ? "" : displayName.trim();
        selectedFunction = Math.floorMod(selectedFunction, 3);
        functionPage = Math.max(0, Math.min(8, functionPage));
        registrationLicenseType = registrationLicenseType == null
            ? "" : registrationLicenseType.trim();
        registrationIssuingAuthority = registrationIssuingAuthority == null
            ? "" : registrationIssuingAuthority.trim();
        starterContainerDisplayName = starterContainerDisplayName == null
            ? "" : starterContainerDisplayName.trim();
        starterContainerCapacity = Math.max(0, starterContainerCapacity);
        starterContainerEmptyMass = Double.isFinite(starterContainerEmptyMass)
            ? Math.max(0.0D, starterContainerEmptyMass) : 0.0D;
    }
}
