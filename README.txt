JOB SRO Timer - Android (fereastra plutitoare peste joc)

VARIANTA A - fara sa instalezi nimic pe PC (GitHub, gratis)
1. Fa un cont pe github.com si creeaza un repository nou (Private e ok).
2. Incarca TOT continutul acestui folder in repository (Add file > Upload files;
   trage folderele "app" si ".github" + fisierele de langa ele).
3. Deschide tab-ul "Actions" > "Build APK" > asteapta ~3-5 minute pana devine verde.
   Daca nu porneste singur: Run workflow.
4. Intra pe rularea terminata > jos la "Artifacts" > descarca "jobsro-timer-apk" (zip).
5. Scoate "app-debug.apk" din zip, copiaza-l pe telefon si instaleaza-l
   (permite "Instalare din surse necunoscute" cand te intreaba).

VARIANTA B - Android Studio
1. Instaleaza Android Studio, File > Open > alege acest folder.
2. Build > Build APK(s). APK-ul apare in app/build/outputs/apk/debug/.

FOLOSIRE
- Deschide aplicatia "JOB SRO Timer": fereastra porneste direct (aplicatia nu are ecran).
- Prima data te trimite sa permiti "Afisare peste alte aplicatii" (alege JOB SRO Timer, activeaza, revino).
- Deschide jocul: fereastra ramane deasupra. Tragi de ea ca sa o muti.
- O atingere arata butonul X (3 secunde); atinge X ca sa inchizi (sau "Opreste" din notificare).
- Ca sa nu fie oprita de Android: Setari > Aplicatii > JOB SRO Timer > Baterie > Fara restrictii.

SETARI (marimi, culori, program, fus orar): la inceputul fisierelor
app/src/main/java/ro/jobsro/timer/OverlayView.kt si OverlayService.kt
