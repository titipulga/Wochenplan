![Wochenplan: die vier Tabs und die beiden Homescreen-Widgets (mit Beispieldaten)](docs/preview.png)

# Wochenplan

Minimalistischer Wochenplaner und Stundenplan für Android 8+ (Kotlin, Compose, Material 3) mit zwei interaktiven Homescreen-Widgets.

## Bauen

JDK 17+ und Android SDK 35. In Android Studio öffnen oder:

    ./gradlew assembleDebug        # app/build/outputs/apk/debug/app-debug.apk
    ./gradlew testDebugUnitTest    # Logik-, Datenbank-, Widget- und UI-Tests (Robolectric)

Für einen Release-Build (`assembleRelease`, R8 aktiv) muss noch ein eigener Signaturschlüssel konfiguriert werden.

## Aufbau

- `data/` Room, DataStore, Backup. Alle Schreibzugriffe laufen über `PlannerRepository`, das danach die Widgets aktualisiert.
- `ui/` Theme, wiederverwendbare Komponenten, die vier Tabs.
- `widget/` `WidgetUpdater` zeichnet beide Widgets neu, `RefreshScheduler` sorgt für den Wechsel um 00:01.
