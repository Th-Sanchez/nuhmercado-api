package com.nuhmercado.api.flyer.port;

public interface FlyerVisionExtractor {

    ExtractedFlyerData extract(byte[] imageBytes, String contentType);
}
