package com.neuroface.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.view.Menu;
import android.view.MenuItem;
import android.widget.PopupMenu;
import android.widget.TextView;
import java.util.Locale;

public final class I18n {
    private I18n() {}
    private static final String[] CODES = {"ru","en","zh","de","fr","es","ja","ko"};
    private static final String[] LABELS = {"Русский","English","中文","Deutsch","Français","Español","日本語","한국어"};
    public static String language(Context c) {
        SharedPreferences p=c.getSharedPreferences("settings",Context.MODE_PRIVATE);
        String saved=p.getString("language",null);
        if(saved!=null) return saved;
        String device=Locale.getDefault().getLanguage();
        for(String code:CODES) if(code.equals(device)) return code;
        return "en";
    }
    public static String t(Context c,String ru) {
        String lang=language(c);
        if("ru".equals(lang)) return ru;
        String[] tr=TRANSLATIONS.get(ru);
        if(tr==null) return ru;
        int i=0; for(;i<CODES.length;i++) if(CODES[i].equals(lang)) break;
        int translationIndex = i - 1;
        return translationIndex >= 0 && translationIndex < tr.length && tr[translationIndex] != null ? tr[translationIndex] : ru;
    }
    public static void showPicker(Context c, TextView anchor, Runnable refresh) {
        PopupMenu menu=new PopupMenu(c,anchor);
        for(int i=0;i<CODES.length;i++) menu.getMenu().add(Menu.NONE,i,i,LABELS[i]);
        menu.setOnMenuItemClickListener(item -> {
            c.getSharedPreferences("settings",Context.MODE_PRIVATE).edit().putString("language",CODES[item.getItemId()]).apply();
            refresh.run(); return true;
        });
        menu.show();
    }
    private static final java.util.Map<String,String[]> TRANSLATIONS=new java.util.HashMap<>();
    static {
        add("Автообновление","Auto-update","自动更新","Auto-Update","Mise à jour auto","Actualización automática","自動更新","자동 업데이트");
        add("Безлимитная сеть","Unmetered network","不限流量网络","Unbegrenztes Netz","Réseau illimité","Red sin límite","従量制以外","무제한 네트워크");
        add("Только проверка","Check only","仅检查","Nur prüfen","Vérifier seulement","Solo comprobar","確認のみ","확인만");
        add("Выкл.","Off","关闭","Aus","Désactivé","Desactivado","オフ","끄기");
        add("Загрузка…","Downloading…","下载中…","Download…","Téléchargement…","Descargando…","ダウンロード中…","다운로드 중…");
        add("Установить","Install","安装","Installieren","Installer","Instalar","インストール","설치");
        add("Другая подпись APK. Обновление поверх этой версии невозможно.","Different APK signature. Cannot update in place.","签名不同，无法覆盖安装。","Andere APK-Signatur. Update nicht möglich.","Signature différente. Mise à jour impossible.","Firma diferente. No se puede actualizar.","署名が異なるため更新できません。","서명이 달라 업데이트할 수 없습니다.");
        add("Не удалось загрузить или проверить APK.","Could not download or verify APK.","无法下载或验证 APK。","APK-Download oder Prüfung fehlgeschlagen.","Téléchargement ou vérification impossible.","No se pudo descargar o verificar el APK.","APKの取得または検証に失敗しました。","APK 다운로드 또는 검증 실패");

        add("Проверить обновления","Check for updates","检查更新","Nach Updates suchen","Rechercher des mises à jour","Buscar actualizaciones","更新を確認","업데이트 확인");
        add("Обновления","Updates","更新","Updates","Mises à jour","Actualizaciones","更新","업데이트");
        add("Проверка…","Checking…","检查中…","Prüfen…","Recherche…","Buscando…","確認中…","확인 중…");
        add("Нет браузера","No browser available","没有浏览器","Kein Browser","Aucun navigateur","No hay navegador","ブラウザがありません","브라우저 없음");
        add("Не удалось проверить обновления.","Update check failed.","检查更新失败。","Updateprüfung fehlgeschlagen.","Échec de la vérification.","Error al buscar actualizaciones.","更新の確認に失敗しました。","업데이트 확인 실패");
        add("Установлена последняя версия","Up to date","已是最新版本","Aktuell","Version à jour","Versión actualizada","最新版です","최신 버전입니다");
        add("Скачать APK","Download APK","下载 APK","APK herunterladen","Télécharger l’APK","Descargar APK","APKをダウンロード","APK 다운로드");
        add("Откройте скачанный APK и подтвердите установку.","Open the downloaded APK and confirm installation.","打开下载的 APK 并确认安装。","APK öffnen und Installation bestätigen.","Ouvrez l’APK téléchargé et confirmez l’installation.","Abre el APK descargado y confirma la instalación.","ダウンロードしたAPKを開き、インストールを確認してください。","다운로드한 APK를 열고 설치를 확인하세요.");
        add("Формат передачи","Stream format","传输格式","Übertragungsformat","Format du flux","Formato de envío","送信形式","전송 형식");
        add("Главная","Home","首页","Start","Accueil","Inicio","ホーム","홈");
        add("Создание своего ZOI","Create your ZOI","创建自己的 ZOI","Eigenen ZOI erstellen","Créer son ZOI","Crear tu ZOI","自分のZOIを作成","나만의 ZOI 만들기");
        add("Качество анализа и фото","Analysis & photo quality","分析和照片质量","Analyse- und Fotoqualität","Qualité d’analyse et photo","Calidad de análisis y fotos","解析と写真の品質","분석 및 사진 품질");
        add("Настройки","Settings","设置","Einstellungen","Paramètres","Ajustes","設定","설정");
        add("Назад","Back","返回","Zurück","Retour","Atrás","戻る","뒤로");
        add("Начать сканирование","Start scanning","开始扫描","Scan starten","Lancer le scan","Iniciar escaneo","スキャン開始","스캔 시작");
        add("Остановить сканирование","Stop scanning","停止扫描","Scan stoppen","Arrêter le scan","Detener escaneo","スキャン停止","스캔 중지");
        add("Язык / Language","Language","语言 / Language","Sprache","Langue","Idioma","言語","언어");
        add("IP-адрес","IP address","IP 地址","IP-Adresse","Adresse IP","Dirección IP","IPアドレス","IP 주소");
        add("Видео","Video","视频","Video","Vidéo","Vídeo","動画","비디오");
        add("Качество","Quality","质量","Qualität","Qualité","Calidad","品質","품질");
        add("Источник","Source","来源","Quelle","Source","Fuente","入力元","소스");
        add("После возврата камера покажет фактические разрешение и FPS. Качество влияет на детализацию анализа и сжатие фото.","Actual resolution and FPS appear on return. Quality controls analysis detail and JPEG compression.","返回后显示实际分辨率和帧率。质量控制分析细节和照片压缩。","Auflösung und FPS erscheinen bei Rückkehr. Qualität regelt Analyse und JPEG-Komprimierung.","Au retour, la résolution et les FPS réels apparaissent. La qualité règle l’analyse et la compression JPEG.","Al volver verás la resolución y los FPS reales. La calidad ajusta el análisis y la compresión JPEG.","戻ると実際の解像度とFPSが表示されます。品質は解析の精度と写真の圧縮率を調整します。","돌아가면 실제 해상도와 FPS가 표시됩니다. 품질은 분석 세부 수준과 사진 압축을 조절합니다.");

        add("inZOI FACE STUDIO","inZOI FACE STUDIO","inZOI FACE STUDIO","inZOI FACE STUDIO","inZOI FACE STUDIO","inZOI FACE STUDIO","inZOI FACE STUDIO","inZOI FACE STUDIO");
        add("НЕОФИЦИАЛЬНЫЙ ИНСТРУМЕНТ ДЛЯ ТВОЕГО ZOI","UNOFFICIAL TOOL FOR YOUR ZOI","为你的 Zoi 打造的非官方工具","INOFFIZIELLES TOOL FÜR DEINEN ZOI","OUTIL NON OFFICIEL POUR TON ZOI","HERRAMIENTA NO OFICIAL PARA TU ZOI","あなたのZoiのための非公式ツール","나만의 Zoi를 위한 비공식 도구");
        add("ОТСЛЕЖИВАНИЕ ЛИЦА","FACE TRACKING","面部追踪","GESICHTSTRACKING","SUIVI DU VISAGE","SEGUIMIENTO FACIAL","フェイストラッキング","얼굴 추적");
        add("СОЗДАТЬ СВОЙ ZOI","CREATE YOUR ZOI","创建你的 Zoi","DEINEN ZOI ERSTELLEN","CRÉER TON ZOI","CREA TU ZOI","Zoiを作成","나만의 Zoi 만들기");
        add("ПОДКЛЮЧЕНИЕ К ПК","PC CONNECTION","连接电脑","PC-VERBINDUNG","CONNEXION AU PC","CONEXIÓN AL PC","PCに接続","PC 연결");
        add("IP компьютера","Computer IP","电脑 IP","PC-IP-Adresse","IP de l’ordinateur","IP del ordenador","PCのIPアドレス","PC IP 주소");
        add("Порт","Port","端口","Port","Port","Puerto","ポート","포트");
        add("НАЧАТЬ ОТСЛЕЖИВАНИЕ","START TRACKING","开始追踪","TRACKING STARTEN","DÉMARRER LE SUIVI","INICIAR SEGUIMIENTO","トラッキング開始","추적 시작");
        add("ОСТАНОВИТЬ","STOP","停止","STOPPEN","ARRÊTER","DETENER","停止","중지");
        add("Инициализация камеры…","Initializing camera…","正在初始化相机…","Kamera wird initialisiert…","Initialisation de la caméra…","Iniciando cámara…","カメラを初期化中…","카메라 초기화 중…");
        add("Камера готова. Укажи IP компьютера.","Camera ready. Enter your PC IP.","相机已就绪。请输入电脑 IP。","Kamera bereit. PC-IP eingeben.","Caméra prête. Saisis l’IP du PC.","Cámara lista. Introduce la IP del PC.","カメラの準備完了。PCのIPを入力してください。","카메라 준비 완료. PC IP를 입력하세요.");
        add("Нужен доступ к фронтальной камере","Front camera access is required","需要前置摄像头权限","Zugriff auf die Frontkamera erforderlich","L’accès à la caméra avant est requis","Se necesita acceso a la cámara frontal","フロントカメラへのアクセスが必要です","전면 카메라 접근 권한이 필요합니다");
        add("Введи IP компьютера","Enter your computer IP","请输入电脑 IP","PC-IP eingeben","Saisis l’IP de ton ordinateur","Introduce la IP del ordenador","PCのIPを入力してください","컴퓨터 IP를 입력하세요");
        add("Неверный UDP-порт","Invalid UDP port","UDP 端口无效","Ungültiger UDP-Port","Port UDP invalide","Puerto UDP no válido","UDPポートが無効です","잘못된 UDP 포트");
        add("Отслеживание остановлено","Tracking stopped","追踪已停止","Tracking gestoppt","Suivi arrêté","Seguimiento detenido","トラッキング停止","추적 중지됨");
        add("СОЗДАТЬ СВОЕГО ZOI","CREATE YOUR ZOI","创建你的 Zoi","DEINEN ZOI ERSTELLEN","CRÉER TON ZOI","CREA TU ZOI","Zoiを作成","나만의 Zoi 만들기");
        add("ПОЛНЫЙ АНАЛИЗ ПРОПОРЦИЙ ЛИЦА ДЛЯ inZOI","FULL FACE PROPORTION ANALYSIS FOR inZOI","inZOI 面部比例完整分析","VOLLSTÄNDIGE GESICHTSPROPORTIONSANALYSE FÜR inZOI","ANALYSE COMPLÈTE DES PROPORTIONS DU VISAGE POUR inZOI","ANÁLISIS COMPLETO DE PROPORCIONES FACIALES PARA inZOI","inZOI向け顔の比率を詳細分析","inZOI 얼굴 비율 전체 분석");
        add("Сделай 3–6 фото: анфас, поворот влево и вправо, оба профиля и ещё один удобный ракурс. Нейтральное выражение, ровный свет, без фильтров. Не меняй расстояние до камеры слишком сильно.","Take 3–6 photos: front, left and right three-quarter views, both profiles, and one extra angle. Keep a neutral expression, even lighting, no filters, and a consistent camera distance.","拍摄 3–6 张照片：正面、左右 3/4 角度、左右侧面以及一个额外角度。保持自然表情、光线均匀、不使用滤镜，并尽量保持拍摄距离一致。","Mache 3–6 Fotos: frontal, links und rechts im Dreiviertelprofil, beide Seitenprofile und einen weiteren Winkel. Neutraler Gesichtsausdruck, gleichmäßiges Licht, keine Filter und möglichst gleicher Abstand.","Prends 3 à 6 photos : de face, trois-quarts gauche et droit, les deux profils et un angle supplémentaire. Expression neutre, lumière uniforme, sans filtre et distance constante.","Haz 3–6 fotos: frontal, tres cuartos izquierdo y derecho, ambos perfiles y otro ángulo. Expresión neutra, luz uniforme, sin filtros y mantén una distancia similar.","正面、左右斜め、左右横顔、さらに別角度の写真を3〜6枚撮影してください。無表情、均一な照明、フィルターなし、カメラとの距離を一定にしてください。","정면, 좌우 3/4, 양쪽 측면 및 추가 각도로 사진을 3~6장 촬영하세요. 중립 표정, 균일한 조명, 필터 없이 카메라 거리를 일정하게 유지하세요.");
        add("СДЕЛАТЬ ФОТО","TAKE PHOTO","拍照","FOTO AUFNEHMEN","PRENDRE UNE PHOTO","HACER FOTO","写真を撮る","사진 촬영");
        add("ДОБАВИТЬ ФОТО ИЗ ГАЛЕРЕИ","ADD PHOTOS FROM GALLERY","从相册添加照片","FOTOS AUS GALERIE HINZUFÜGEN","AJOUTER DES PHOTOS DE LA GALERIE","AÑADIR FOTOS DE LA GALERÍA","ギャラリーから写真を追加","갤러리에서 사진 추가");
        add("Камера запускается…","Starting camera…","正在启动相机…","Kamera startet…","Démarrage de la caméra…","Iniciando cámara…","カメラを起動中…","카메라 시작 중…");
        add("ПОСТРОИТЬ МОЙ ПРОФИЛЬ ЛИЦА","BUILD MY FACE PROFILE","生成我的面部档案","MEIN GESICHTSPROFIL ERSTELLEN","CRÉER MON PROFIL FACIAL","CREAR MI PERFIL FACIAL","顔のプロフィールを作成","얼굴 프로필 만들기");
        add("Добавь от 3 до 6 фотографий, чтобы построить профиль.","Add 3 to 6 photos to build your profile.","添加 3 至 6 张照片以生成档案。","Füge 3 bis 6 Fotos hinzu, um dein Profil zu erstellen.","Ajoute 3 à 6 photos pour créer ton profil.","Añade de 3 a 6 fotos para crear tu perfil.","プロフィール作成には写真を3〜6枚追加してください。","프로필을 만들려면 사진을 3~6장 추가하세요.");
        add("Камера готова","Camera ready","相机已就绪","Kamera bereit","Caméra prête","Cámara lista","カメラ準備完了","카메라 준비 완료");
        add("Фото сохранено","Photo saved","照片已保存","Foto gespeichert","Photo enregistrée","Foto guardada","写真を保存しました","사진 저장됨");
        add("Анализирую геометрию лица…","Analyzing facial geometry…","正在分析面部几何…","Gesichtsgeometrie wird analysiert…","Analyse de la géométrie du visage…","Analizando la geometría facial…","顔の形状を分析中…","얼굴 기하 구조 분석 중…");
        add("Лицо не распознано","Face not detected","未检测到人脸","Kein Gesicht erkannt","Visage non détecté","No se detectó ningún rostro","顔を認識できません","얼굴을 인식하지 못했습니다");
        add("Профиль построен","Profile created","档案已生成","Profil erstellt","Profil créé","Perfil creado","プロフィールを作成しました","프로필 생성 완료");
        add("ПОЛНЫЙ ГЕОМЕТРИЧЕСКИЙ ПРОФИЛЬ ЛИЦА","FULL GEOMETRIC FACE PROFILE","完整面部几何档案","VOLLSTÄNDIGES GEOMETRISCHES GESICHTSPROFIL","PROFIL GÉOMÉTRIQUE COMPLET DU VISAGE","PERFIL GEOMÉTRICO FACIAL COMPLETO","顔の完全な幾何学的プロフィール","전체 얼굴 기하 프로필");
        add("КАК ИСПОЛЬЗОВАТЬ В inZOI","HOW TO USE IN inZOI","如何在 inZOI 中使用","VERWENDUNG IN inZOI","UTILISATION DANS inZOI","CÓMO USARLO EN inZOI","inZOIでの使い方","inZOI에서 사용하는 방법");
        add("ТОЧНОСТЬ И ОГРАНИЧЕНИЯ","ACCURACY AND LIMITATIONS","准确性与限制","GENAUIGKEIT UND EINSCHRÄNKUNGEN","PRÉCISION ET LIMITES","PRECISIÓN Y LIMITACIONES","精度と制限","정확도 및 제한 사항");


        add("ЯЗЫК / LANGUAGE","LANGUAGE","语言","SPRACHE","LANGUE","IDIOMA","言語","언어");
        add("Для Face Studio нужен доступ к камере","Face Studio needs camera access","Face Studio 需要相机权限","Face Studio benötigt Kamerazugriff","Face Studio nécessite l’accès à la caméra","Face Studio necesita acceso a la cámara","Face Studioにはカメラへのアクセスが必要です","Face Studio에 카메라 권한이 필요합니다");
        add("Не удалось открыть хранилище фотографий","Could not open photo storage","无法打开照片存储","Fotospeicher konnte nicht geöffnet werden","Impossible d’ouvrir le stockage des photos","No se pudo abrir el almacenamiento de fotos","写真ストレージを開けませんでした","사진 저장소를 열 수 없습니다");
        add("Ошибка анализа","Analysis error","分析错误","Analysefehler","Erreur d’analyse","Error de análisis","分析エラー","분석 오류");
        add("Не удалось распознать лицо. Попробуй кадры анфас и в три четверти при хорошем освещении. Не используй групповые фотографии.","Face not detected. Try front and three-quarter shots in good light. Do not use group photos.","未检测到人脸。请在良好光线下尝试正面和斜侧面照片。请勿使用合照。","Gesicht nicht erkannt. Versuche Frontal- und Dreiviertelaufnahmen bei gutem Licht. Keine Gruppenfotos verwenden.","Visage non détecté. Essaie des photos de face et de trois-quarts avec un bon éclairage. Évite les photos de groupe.","No se detectó el rostro. Prueba fotos frontales y de tres cuartos con buena luz. No uses fotos de grupo.","顔を検出できません。明るい場所で正面と斜めの写真を試してください。集合写真は使わないでください。","얼굴을 감지하지 못했습니다. 밝은 곳에서 정면 및 3/4 사진을 사용하세요. 단체 사진은 사용하지 마세요.");
        add("ПОЛНЫЙ ГЕОМЕТРИЧЕСКИЙ ПРОФИЛЬ ЛИЦА","FULL GEOMETRIC FACE PROFILE","完整面部几何档案","VOLLSTÄNDIGES GEOMETRISCHES GESICHTSPROFIL","PROFIL GÉOMÉTRIQUE COMPLET DU VISAGE","PERFIL GEOMÉTRICO FACIAL COMPLETO","顔の完全な幾何学的プロフィール","전체 얼굴 기하 프로필");
        add("Успешно распознано: ","Successfully detected: ","成功识别：","Erfolgreich erkannt: ","Détectés avec succès : ","Detectados correctamente: ","認識成功：","성공적으로 인식됨: ");
        add(" из "," of "," / "," von "," sur "," de "," / "," / ");
        add("Измерено характеристик: ","Measurements: ","测量项目：","Gemessene Merkmale: ","Mesures : ","Mediciones: ","測定項目：","측정 항목: ");
        add("разброс ракурсов: ","view variation: ","视角差异：","Abweichung zwischen Ansichten: ","variation entre les angles : ","variación entre ángulos: ","角度差：","각도 편차: ");
        add("КАК ИСПОЛЬЗОВАТЬ В inZOI","HOW TO USE IN inZOI","如何在 inZOI 中使用","VERWENDUNG IN inZOI","UTILISATION DANS inZOI","CÓMO USARLO EN inZOI","inZOIでの使い方","inZOI에서 사용하는 방법");
        add("1. Начни с формы головы и общей ширины/высоты.","1. Start with head shape and overall width/height.","1. 从头部形状及整体宽高开始。","1. Beginne mit Kopfform sowie Gesamtbreite und -höhe.","1. Commence par la forme de la tête et ses dimensions globales.","1. Empieza por la forma de la cabeza y sus dimensiones generales.","1. 頭の形と全体の幅・高さから調整します。","1. 머리 형태와 전체 너비·높이부터 조정하세요.");
        add("2. Перейди к лбу, бровям и глазам.","2. Adjust the forehead, eyebrows, and eyes.","2. 然后调整额头、眉毛和眼睛。","2. Passe zu Stirn, Augenbrauen und Augen.","2. Ajuste ensuite le front, les sourcils et les yeux.","2. Continúa con la frente, las cejas y los ojos.","2. 次に額、眉、目を調整します。","2. 다음으로 이마, 눈썹, 눈을 조정하세요.");
        add("3. Настрой нос, скулы, щёки и рот.","3. Adjust the nose, cheekbones, cheeks, and mouth.","3. 调整鼻子、颧骨、脸颊和嘴部。","3. Passe zu Nase, Wangenknochen, Wangen und Mund.","3. Ajuste le nez, les pommettes, les joues et la bouche.","3. Ajusta la nariz, los pómulos, las mejillas y la boca.","3. 鼻、頬骨、頬、口を調整します。","3. 코, 광대, 볼, 입을 조정하세요.");
        add("4. Заверши челюстью, подбородком и деталями.","4. Finish with the jaw, chin, and details.","4. 最后调整下颌、下巴和细节。","4. Schließe mit Kiefer, Kinn und Details ab.","4. Termine par la mâchoire, le menton et les détails.","4. Termina con la mandíbula, la barbilla y los detalles.","4. 最後に顎、あご先、細部を調整します。","4. 턱, 턱끝 및 세부 사항을 마무리하세요.");
        add("ТОЧНОСТЬ И ОГРАНИЧЕНИЯ","ACCURACY AND LIMITATIONS","准确性与限制","GENAUIGKEIT UND EINSCHRÄNKUNGEN","PRÉCISION ET LIMITES","PRECISIÓN Y LIMITACIONES","精度と制限","정확도 및 제한 사항");
        add("Это геометрические отношения по 3D-ориентирам MediaPipe, а не значения игровых ползунков. Нельзя напрямую подставлять эти числа в inZOI: для этого требуется отдельная калибровка каждого ползунка на игровом персонаже. Профиль помогает воспроизводить пропорции, но не гарантирует точное совпадение.","These are geometric ratios derived from MediaPipe 3D landmarks, not in-game slider values. Do not enter them directly into inZOI; each slider needs separate calibration against an in-game character. The profile helps reproduce proportions but cannot guarantee an exact match.","这些数值是根据 MediaPipe 3D 特征点计算的几何比例，并非游戏滑块数值。不能直接输入 inZOI；每个滑块都需要在游戏角色上单独校准。该档案可帮助还原比例，但无法保证完全一致。","Dies sind geometrische Verhältnisse aus den 3D-Landmarks von MediaPipe, keine Spielreglerwerte. Nicht direkt in inZOI eingeben; jeder Regler muss separat am Spielfigur-Modell kalibriert werden. Das Profil hilft bei den Proportionen, garantiert aber keine exakte Übereinstimmung.","Il s’agit de rapports géométriques issus des repères 3D de MediaPipe, pas de valeurs des curseurs du jeu. Ne les saisis pas directement dans inZOI : chaque curseur doit être calibré séparément sur un personnage du jeu. Le profil aide à reproduire les proportions sans garantir une correspondance exacte.","Son proporciones geométricas calculadas a partir de puntos 3D de MediaPipe, no valores de los controles del juego. No las introduzcas directamente en inZOI: cada control requiere calibración individual con un personaje del juego. El perfil ayuda a reproducir proporciones, pero no garantiza una coincidencia exacta.","これはMediaPipeの3Dランドマークから算出した幾何学的比率であり、ゲーム内スライダーの値ではありません。inZOIに直接入力しないでください。各スライダーはゲーム内キャラクターで個別に調整する必要があります。比率の再現を助けますが、完全一致は保証しません。","이는 MediaPipe 3D 랜드마크로 계산한 기하학적 비율이며 게임 슬라이더 값이 아닙니다. inZOI에 직접 입력하지 마세요. 각 슬라이더는 게임 캐릭터를 기준으로 별도 보정해야 합니다. 비율 재현에 도움을 주지만 완벽한 일치를 보장하지 않습니다.");
        add("Фотографии с разных ракурсов дают разный масштаб и перспективу. Если разброс велик, пересними кадры при одинаковом расстоянии и мягком освещении.","Different angles introduce scale and perspective differences. If variation is high, retake photos at a consistent distance with soft lighting.","不同角度会带来比例和透视差异。如果数据波动较大，请保持拍摄距离一致，并在柔和光线下重新拍摄。","Unterschiedliche Blickwinkel verändern Maßstab und Perspektive. Bei großen Abweichungen die Fotos mit gleichem Abstand und weichem Licht erneut aufnehmen.","Les différents angles modifient l’échelle et la perspective. Si les écarts sont importants, reprends les photos à distance constante avec une lumière douce.","Los distintos ángulos cambian la escala y la perspectiva. Si hay mucha variación, repite las fotos a una distancia constante y con luz suave.","角度によってスケールと遠近感が変わります。ばらつきが大きい場合は、距離を一定にして柔らかい光で撮り直してください。","각도에 따라 크기와 원근이 달라집니다. 편차가 크면 일정한 거리와 부드러운 조명에서 다시 촬영하세요.");
        add("Не обработано кадров: ","Frames not processed: ","未处理帧数：","Nicht verarbeitete Bilder: ","Images non traitées : ","Fotogramas no procesados: ","未処理フレーム：","처리되지 않은 프레임: ");
        add("Ошибка камеры: ","Camera error: ","相机错误：","Kamerafehler: ","Erreur de caméra : ","Error de cámara: ","カメラエラー：","카메라 오류: ");
        add("Ошибка фото: ","Photo error: ","照片错误：","Foto-Fehler: ","Erreur photo : ","Error de foto: ","写真エラー：","사진 오류: ");
        add("Отправка данных на ","Sending data to ","正在向以下地址发送数据：","Daten werden gesendet an ","Envoi des données vers ","Enviando datos a ","データ送信先：","데이터 전송 대상: ");
        add("Ошибка модели: ","Model error: ","模型错误：","Modellfehler: ","Erreur du modèle : ","Error del modelo: ","モデルエラー：","모델 오류: ");
        add("Ошибка запуска: ","Startup error: ","启动错误：","Startfehler: ","Erreur au démarrage : ","Error de inicio: ","起動エラー：","시작 오류: ");
        add("Ошибка кадра: ","Frame error: ","帧错误：","Frame-Fehler: ","Erreur d’image : ","Error de fotograma: ","フレームエラー：","프레임 오류: ");
        add("Сеть: ","Network: ","网络：","Netzwerk: ","Réseau : ","Red: ","ネットワーク：","네트워크: ");

        add("Ширина лица / высота лица","Face width / face height","脸宽 / 脸高","Gesichtsbreite / Gesichtshöhe","Largeur du visage / hauteur du visage","Ancho de la cara / altura de la cara","顔幅 / 顔の高さ","얼굴 너비 / 얼굴 높이");
        add("Ширина верхней части / ширина лица","Upper-face width / face width","上脸宽度 / 脸宽","Breite des oberen Gesichts / Gesichtsbreite","Largeur du haut du visage / largeur du visage","Ancho de la parte superior / ancho de la cara","上顔面の幅 / 顔幅","윗얼굴 너비 / 얼굴 너비");
        add("Ширина нижней части / ширина лица","Lower-face width / face width","下脸宽度 / 脸宽","Breite des unteren Gesichts / Gesichtsbreite","Largeur du bas du visage / largeur du visage","Ancho de la parte inferior / ancho de la cara","下顔面の幅 / 顔幅","아랫얼굴 너비 / 얼굴 너비");
        add("Высота средней зоны / высота лица","Midface height / face height","中面部高度 / 脸高","Höhe der Gesichtsmitte / Gesichtshöhe","Hauteur du milieu du visage / hauteur du visage","Altura de la zona media / altura de la cara","中顔面の高さ / 顔の高さ","중안면 높이 / 얼굴 높이");
        add("Высота лба / высота лица","Forehead height / face height","额头高度 / 脸高","Stirnhöhe / Gesichtshöhe","Hauteur du front / hauteur du visage","Altura de la frente / altura de la cara","額の高さ / 顔の高さ","이마 높이 / 얼굴 높이");
        add("Расстояние между бровями / ширина лица","Eyebrow spacing / face width","眉间距 / 脸宽","Augenbrauenabstand / Gesichtsbreite","Écart entre les sourcils / largeur du visage","Distancia entre cejas / ancho de la cara","眉間の距離 / 顔幅","눈썹 사이 거리 / 얼굴 너비");
        add("Длина левой брови / ширина лица","Left eyebrow length / face width","左眉长度 / 脸宽","Länge der linken Augenbraue / Gesichtsbreite","Longueur du sourcil gauche / largeur du visage","Longitud de ceja izquierda / ancho de la cara","左眉の長さ / 顔幅","왼쪽 눈썹 길이 / 얼굴 너비");
        add("Длина правой брови / ширина лица","Right eyebrow length / face width","右眉长度 / 脸宽","Länge der rechten Augenbraue / Gesichtsbreite","Longueur du sourcil droit / largeur du visage","Longitud de ceja derecha / ancho de la cara","右眉の長さ / 顔幅","오른쪽 눈썹 길이 / 얼굴 너비");
        add("Ширина левого глаза / ширина лица","Left eye width / face width","左眼宽度 / 脸宽","Breite des linken Auges / Gesichtsbreite","Largeur de l’œil gauche / largeur du visage","Ancho del ojo izquierdo / ancho de la cara","左目の幅 / 顔幅","왼쪽 눈 너비 / 얼굴 너비");
        add("Ширина правого глаза / ширина лица","Right eye width / face width","右眼宽度 / 脸宽","Breite des rechten Auges / Gesichtsbreite","Largeur de l’œil droit / largeur du visage","Ancho del ojo derecho / ancho de la cara","右目の幅 / 顔幅","오른쪽 눈 너비 / 얼굴 너비");
        add("Высота левого глаза / ширина лица","Left eye height / face width","左眼高度 / 脸宽","Höhe des linken Auges / Gesichtsbreite","Hauteur de l’œil gauche / largeur du visage","Altura del ojo izquierdo / ancho de la cara","左目の高さ / 顔幅","왼쪽 눈 높이 / 얼굴 너비");
        add("Высота правого глаза / ширина лица","Right eye height / face width","右眼高度 / 脸宽","Höhe des rechten Auges / Gesichtsbreite","Hauteur de l’œil droit / largeur du visage","Altura del ojo derecho / ancho de la cara","右目の高さ / 顔幅","오른쪽 눈 높이 / 얼굴 너비");
        add("Межглазное расстояние / ширина лица","Inter-eye distance / face width","眼间距 / 脸宽","Augenabstand / Gesichtsbreite","Distance interoculaire / largeur du visage","Distancia entre ojos / ancho de la cara","目の間隔 / 顔幅","눈 사이 거리 / 얼굴 너비");
        add("Размер левого зрачка / ширина лица","Left iris size / face width","左虹膜大小 / 脸宽","Größe der linken Iris / Gesichtsbreite","Taille de l’iris gauche / largeur du visage","Tamaño del iris izquierdo / ancho de la cara","左虹彩の大きさ / 顔幅","왼쪽 홍채 크기 / 얼굴 너비");
        add("Размер правого зрачка / ширина лица","Right iris size / face width","右虹膜大小 / 脸宽","Größe der rechten Iris / Gesichtsbreite","Taille de l’iris droit / largeur du visage","Tamaño del iris derecho / ancho de la cara","右虹彩の大きさ / 顔幅","오른쪽 홍채 크기 / 얼굴 너비");
        add("Ширина переносицы / ширина лица","Nasal bridge width / face width","鼻梁宽度 / 脸宽","Nasenrückenbreite / Gesichtsbreite","Largeur de l’arête du nez / largeur du visage","Ancho del puente nasal / ancho de la cara","鼻梁の幅 / 顔幅","콧대 너비 / 얼굴 너비");
        add("Ширина носа / ширина лица","Nose width / face width","鼻宽 / 脸宽","Nasenbreite / Gesichtsbreite","Largeur du nez / largeur du visage","Ancho de la nariz / ancho de la cara","鼻幅 / 顔幅","코 너비 / 얼굴 너비");
        add("Длина носа / высота лица","Nose length / face height","鼻长 / 脸高","Nasenlänge / Gesichtshöhe","Longueur du nez / hauteur du visage","Longitud de la nariz / altura de la cara","鼻の長さ / 顔の高さ","코 길이 / 얼굴 높이");
        add("Выступ кончика носа (Z)","Nose tip projection (Z)","鼻尖突出度 (Z)","Nasenspitzenprojektion (Z)","Projection de la pointe du nez (Z)","Proyección de la punta nasal (Z)","鼻先の突出 (Z)","코끝 돌출 (Z)");
        add("Ширина левой скулы / ширина лица","Left cheekbone width / face width","左颧骨宽度 / 脸宽","Breite des linken Wangenknochens / Gesichtsbreite","Largeur de la pommette gauche / largeur du visage","Ancho del pómulo izquierdo / ancho de la cara","左頬骨の幅 / 顔幅","왼쪽 광대 너비 / 얼굴 너비");
        add("Ширина правой скулы / ширина лица","Right cheekbone width / face width","右颧骨宽度 / 脸宽","Breite des rechten Wangenknochens / Gesichtsbreite","Largeur de la pommette droite / largeur du visage","Ancho del pómulo derecho / ancho de la cara","右頬骨の幅 / 顔幅","오른쪽 광대 너비 / 얼굴 너비");
        add("Высота левой щеки / высота лица","Left cheek height / face height","左脸颊高度 / 脸高","Höhe der linken Wange / Gesichtshöhe","Hauteur de la joue gauche / hauteur du visage","Altura de la mejilla izquierda / altura de la cara","左頬の高さ / 顔の高さ","왼쪽 볼 높이 / 얼굴 높이");
        add("Высота правой щеки / высота лица","Right cheek height / face height","右脸颊高度 / 脸高","Höhe der rechten Wange / Gesichtshöhe","Hauteur de la joue droite / hauteur du visage","Altura de la mejilla derecha / altura de la cara","右頬の高さ / 顔の高さ","오른쪽 볼 높이 / 얼굴 높이");
        add("Ширина рта / ширина лица","Mouth width / face width","嘴宽 / 脸宽","Mundbreite / Gesichtsbreite","Largeur de la bouche / largeur du visage","Ancho de la boca / ancho de la cara","口幅 / 顔幅","입 너비 / 얼굴 너비");
        add("Высота ротовой щели / ширина лица","Mouth opening / face width","口裂高度 / 脸宽","Mundöffnung / Gesichtsbreite","Ouverture de la bouche / largeur du visage","Abertura de la boca / ancho de la cara","口の開き / 顔幅","입 벌림 / 얼굴 너비");
        add("Ширина верхней губы / ширина лица","Upper lip width / face width","上唇宽度 / 脸宽","Breite der Oberlippe / Gesichtsbreite","Largeur de la lèvre supérieure / largeur du visage","Ancho del labio superior / ancho de la cara","上唇の幅 / 顔幅","윗입술 너비 / 얼굴 너비");
        add("Ширина нижней губы / ширина лица","Lower lip width / face width","下唇宽度 / 脸宽","Breite der Unterlippe / Gesichtsbreite","Largeur de la lèvre inférieure / largeur du visage","Ancho del labio inferior / ancho de la cara","下唇の幅 / 顔幅","아랫입술 너비 / 얼굴 너비");
        add("Ширина челюсти / ширина лица","Jaw width / face width","下颌宽度 / 脸宽","Kieferbreite / Gesichtsbreite","Largeur de la mâchoire / largeur du visage","Ancho de la mandíbula / ancho de la cara","顎幅 / 顔幅","턱 너비 / 얼굴 너비");
        add("Ширина подбородка / ширина лица","Chin width / face width","下巴宽度 / 脸宽","Kinnbreite / Gesichtsbreite","Largeur du menton / largeur du visage","Ancho de la barbilla / ancho de la cara","あご先の幅 / 顔幅","턱끝 너비 / 얼굴 너비");
        add("Высота подбородка / высота лица","Chin height / face height","下巴高度 / 脸高","Kinnhöhe / Gesichtshöhe","Hauteur du menton / hauteur du visage","Altura de la barbilla / altura de la cara","あご先の高さ / 顔の高さ","턱끝 높이 / 얼굴 높이");
        add("Выступ подбородка (Z)","Chin projection (Z)","下巴突出度 (Z)","Kinnprojektion (Z)","Projection du menton (Z)","Proyección de la barbilla (Z)","あご先の突出 (Z)","턱끝 돌출 (Z)");
        add("Асимметрия глаз","Eye asymmetry","眼部不对称","Augenasymmetrie","Asymétrie des yeux","Asimetría de los ojos","目の非対称性","눈 비대칭");
        add("Асимметрия бровей","Eyebrow asymmetry","眉毛不对称","Augenbrauenasymmetrie","Asymétrie des sourcils","Asimetría de las cejas","眉の非対称性","눈썹 비대칭");
        add("Асимметрия скул","Cheekbone asymmetry","颧骨不对称","Wangenknochen-Asymmetrie","Asymétrie des pommettes","Asimetría de los pómulos","頬骨の非対称性","광대 비대칭");
        add("Наклон линии глаз","Eye-line tilt","眼线倾斜","Neigung der Augenlinie","Inclinaison de la ligne des yeux","Inclinación de la línea de los ojos","目のラインの傾き","눈 라인 기울기");
        add("Наклон линии рта","Mouth-line tilt","嘴线倾斜","Neigung der Mundlinie","Inclinaison de la ligne de la bouche","Inclinación de la línea de la boca","口のラインの傾き","입 라인 기울기");
        add("Наклон контура челюсти","Jawline tilt","下颌轮廓倾斜","Neigung der Kieferkontur","Inclinaison du contour de la mâchoire","Inclinación del contorno mandibular","顎ラインの傾き","턱선 기울기");
        add("Глубина носа относительно лица","Nose depth relative to face","鼻部相对面部深度","Nasentiefe relativ zum Gesicht","Profondeur du nez par rapport au visage","Profundidad de la nariz respecto a la cara","顔に対する鼻の奥行き","얼굴 대비 코 깊이");
        add("Глубина средней зоны лица","Midface depth","中面部深度","Tiefe der Gesichtsmitte","Profondeur du milieu du visage","Profundidad de la zona media","中顔面の奥行き","중안면 깊이");
        add("Относительная глубина подбородка","Relative chin depth","下巴相对深度","Relative Kinn-Tiefe","Profondeur relative du menton","Profundidad relativa de la barbilla","あご先の相対的な奥行き","턱끝 상대 깊이");

        add("кадров","frames","帧","Bilder","images","fotogramas","フレーム","프레임");
        add("фото: ","photos: ","照片：","Fotos: ","photos : ","fotos: ","写真：","사진: ");
        add("Фото сохранено","Photo saved","照片已保存","Foto gespeichert","Photo enregistrée","Foto guardada","写真を保存しました","사진 저장됨");
        add("Добавлено из галереи: ","Added from gallery: ","从图库添加：","Aus Galerie hinzugefügt: ","Ajoutées depuis la galerie : ","Añadidas desde la galería: ","ギャラリーから追加：","갤러리에서 추가: ");
        add("Анализирую","Analyzing","正在分析","Analyse läuft","Analyse en cours","Analizando","分析中","분석 중");
        add("Готово","Ready","完成","Fertig","Terminé","Listo","完了","완료");
        add("Попробуй ещё раз","Try again","请重试","Erneut versuchen","Réessaie","Inténtalo de nuevo","もう一度お試しください","다시 시도하세요");
        add("Анализ завершён","Analysis complete","分析完成","Analyse abgeschlossen","Analyse terminée","Análisis completado","分析完了","분석 완료");

        add("ОБЩАЯ ФОРМА И ПРОПОРЦИИ","OVERALL SHAPE AND PROPORTIONS","整体形状与比例","GESAMTFORM UND PROPORTIONEN","FORME GÉNÉRALE ET PROPORTIONS","FORMA GENERAL Y PROPORCIONES","全体の形状と比率","전체 형태 및 비율");
        add("ЛОБ И БРОВИ","FOREHEAD AND EYEBROWS","额头与眉毛","STIRN UND AUGENBRAUEN","FRONT ET SOURCILS","FRENTE Y CEJAS","額と眉","이마와 눈썹");
        add("ГЛАЗА И ВЗГЛЯД","EYES AND GAZE","眼睛与眼神","AUGEN UND BLICK","YEUX ET REGARD","OJOS Y MIRADA","目と視線","눈과 시선");
        add("НОС","NOSE","鼻子","NASE","NEZ","NARIZ","鼻","코");
        add("СКУЛЫ И ЩЁКИ","CHEEKBONES AND CHEEKS","颧骨与脸颊","WANGENKNOCHEN UND WANGEN","POMMETTES ET JOUES","PÓMULOS Y MEJILLAS","頬骨と頬","광대뼈와 볼");
        add("РОТ И ГУБЫ","MOUTH AND LIPS","嘴与嘴唇","MUND UND LIPPEN","BOUCHE ET LÈVRES","BOCA Y LABIOS","口と唇","입과 입술");
        add("ЧЕЛЮСТЬ И ПОДБОРОДОК","JAW AND CHIN","下颌与下巴","KIEFER UND KINN","MÂCHOIRE ET MENTON","MANDÍBULA Y BARBILLA","顎とあご先","턱과 턱끝");
        add("ГЛУБИНА И ПРОФИЛЬ","DEPTH AND PROFILE","深度与侧面轮廓","TIEFE UND PROFIL","PROFONDEUR ET PROFIL","PROFUNDIDAD Y PERFIL","奥行きと横顔","깊이와 측면");

        add("ЯЗЫК","LANGUAGE","语言","SPRACHE","LANGUE","IDIOMA","言語","언어");
        add("СОХРАНИТЬ","SAVE","保存","SPEICHERN","ENREGISTRER","GUARDAR","保存","저장");
        add("НАСТРОЙКИ","SETTINGS","设置","EINSTELLUNGEN","PARAMÈTRES","AJUSTES","設定","설정");
        add("ОТОБРАЖЕНИЕ","DISPLAY","显示","ANZEIGE","AFFICHAGE","PANTALLA","表示","화면");
        add("ПОДКЛЮЧЕНИЕ","CONNECTION","连接","VERBINDUNG","CONNEXION","CONEXIÓN","接続","연결");
        add("ВИДЕО","VIDEO","视频","VIDEO","VIDÉO","VÍDEO","ビデオ","비디오");
        add("КАМЕРА И ОБРАБОТКА","CAMERA AND PROCESSING","相机与处理","KAMERA UND VERARBEITUNG","CAMÉRA ET TRAITEMENT","CÁMARA Y PROCESAMIENTO","カメラと処理","카메라 및 처리");
        add("Показывать точки на лице","Show face landmarks","显示面部关键点","Gesichtspunkte anzeigen","Afficher les points du visage","Mostrar puntos faciales","顔のランドマークを表示","얼굴 랜드마크 표시");
        add("Качество обработки","Processing quality","处理质量","Verarbeitungsqualität","Qualité de traitement","Calidad de procesamiento","処理品質","처리 품질");
        add("Частота кадров","Frame rate","帧率","Bildrate","Fréquence d’images","Frecuencia de fotogramas","フレームレート","프레임 속도");
        add("Разрешение","Resolution","分辨率","Auflösung","Résolution","Resolución","解像度","해상도");
        add("Источник камеры","Camera source","摄像头来源","Kameraquelle","Source de la caméra","Fuente de la cámara","カメラソース","카메라 소스");
        add("Экономное","Power saving","省电","Energiesparend","Économique","Ahorro de energía","省電力","절전");
        add("Сбалансированное","Balanced","均衡","Ausgewogen","Équilibré","Equilibrado","バランス","균형");
        add("Высокое","High","高","Hoch","Élevée","Alta","高","높음");
        add("Фронтальная камера","Front camera","前置摄像头","Frontkamera","Caméra avant","Cámara frontal","フロントカメラ","전면 카메라");
        add("Основная камера","Rear camera","后置摄像头","Rückkamera","Caméra arrière","Cámara trasera","背面カメラ","후면 카메라");
        add("Укажи IP компьютера","Enter a computer IP","请输入电脑 IP","PC-IP eingeben","Saisis l’IP du PC","Introduce la IP del PC","PCのIPを入力してください","PC IP를 입력하세요");
        add("Порт: 1–65535","Port: 1–65535","端口：1–65535","Port: 1–65535","Port : 1–65535","Puerto: 1–65535","ポート: 1～65535","포트: 1–65535");
        add("Настройки сохранены","Settings saved","设置已保存","Einstellungen gespeichert","Paramètres enregistrés","Ajustes guardados","設定を保存しました","설정이 저장되었습니다");
        add("Изменения параметров камеры применяются после возврата на главный экран. Доступные FPS и разрешения зависят от камеры устройства.","Camera settings apply when you return to the main screen. Available frame rates and resolutions depend on your device camera.","返回主屏幕后应用相机设置。可用帧率和分辨率取决于设备摄像头。","Kameraeinstellungen werden nach der Rückkehr zum Hauptbildschirm übernommen. Verfügbare Bildraten und Auflösungen hängen von der Gerätekamera ab.","Les réglages de la caméra s’appliquent au retour à l’écran principal. Les fréquences et résolutions disponibles dépendent de la caméra de l’appareil.","Los ajustes de cámara se aplican al volver a la pantalla principal. Las frecuencias y resoluciones disponibles dependen de la cámara del dispositivo.","カメラ設定はメイン画面に戻ると適用されます。利用可能なフレームレートと解像度は端末のカメラによって異なります。","카메라 설정은 메인 화면으로 돌아갈 때 적용됩니다. 사용 가능한 프레임 속도와 해상도는 기기 카메라에 따라 다릅니다.");
        add("FPS задаёт частоту обработки кадров распознавания лица; частота предпросмотра зависит от камеры. Доступные разрешения зависят от устройства.","FPS sets the face-tracking processing rate; preview refresh depends on the camera. Available resolutions depend on your device.","FPS 设置人脸识别处理帧率；预览刷新率取决于摄像头。可用分辨率取决于设备。","FPS legt die Verarbeitungsrate der Gesichtserkennung fest; die Vorschau hängt von der Kamera ab. Verfügbare Auflösungen hängen vom Gerät ab.","Le FPS définit la fréquence de traitement du suivi facial ; l’aperçu dépend de la caméra. Les résolutions disponibles dépendent de l’appareil.","Los FPS determinan la frecuencia de procesamiento del seguimiento facial; la vista previa depende de la cámara. Las resoluciones disponibles dependen del dispositivo.","FPSは顔追跡の処理頻度を設定します。プレビューの更新頻度はカメラによって異なります。利用可能な解像度は端末によります。","FPS는 얼굴 추적 처리 빈도를 설정합니다. 미리보기 갱신률은 카메라에 따라 다릅니다. 사용 가능한 해상도는 기기에 따라 다릅니다。");
    }
    private static void add(String key,String... values){ TRANSLATIONS.put(key,values); }
}