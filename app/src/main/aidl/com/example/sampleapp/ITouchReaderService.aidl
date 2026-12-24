package com.example.sampleapp;

import com.example.sampleapp.ITouchCallback;

interface ITouchReaderService {
    void startReading(ITouchCallback callback);
    void destroy();
}
