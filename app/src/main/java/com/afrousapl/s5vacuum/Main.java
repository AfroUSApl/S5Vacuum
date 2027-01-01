package com.afrousapl.s5vacuum;

/** Runs before everything else, so that the log is ready for widgets and notifications too. */
public class Main extends android.app.Application {
    @Override public void onCreate() { super.onCreate(); App.logFile = new java.io.File(getFilesDir(), "log.txt"); }
}
