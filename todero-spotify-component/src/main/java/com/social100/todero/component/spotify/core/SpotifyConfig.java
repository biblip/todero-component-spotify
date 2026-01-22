package com.social100.todero.component.spotify.core;

public final class SpotifyConfig {
  private final String clientId;
  private final String redirectUrl;
  private final String deviceId;

  private SpotifyConfig(Builder builder) {
    this.clientId = builder.clientId;
    this.redirectUrl = builder.redirectUrl;
    this.deviceId = builder.deviceId;
  }

  // Convenience factory
  public static Builder builder() {
    return new Builder();
  }

  // Getters only (immutability)
  public String getClientId() {
    return clientId;
  }

  public String getRedirectUrl() {
    return redirectUrl;
  }

  public String getDeviceId() {
    return deviceId;
  }

  // Builder
  public static class Builder {
    private String clientId;
    private String redirectUrl;
    private String deviceId;

    public Builder clientId(String clientId) {
      this.clientId = clientId;
      return this;
    }

    public Builder redirectUrl(String redirectUrl) {
      this.redirectUrl = redirectUrl;
      return this;
    }

    public Builder deviceId(String deviceId) {
      this.deviceId = deviceId;
      return this;
    }

    public SpotifyConfig build() {
      return new SpotifyConfig(this);
    }
  }
}
