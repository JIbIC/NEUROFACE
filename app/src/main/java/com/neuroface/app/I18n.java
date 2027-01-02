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
        return i<tr.length && tr[i]!=null ? tr[i] : ru;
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

        add("ОБЩАЯ ФОРМА И ПРОПОРЦИИ","OVERALL SHAPE AND PROPORTIONS","整体形状与比例","GESAMTFORM UND PROPORTIONEN","FORME GÉNÉRALE ET PROPORTIONS","FORMA GENERAL Y PROPORCIONES","全体の形状と比率","전체 형태 및 비율");
        add("ЛОБ И БРОВИ","FOREHEAD AND EYEBROWS","额头与眉毛","STIRN UND AUGENBRAUEN","FRONT ET SOURCILS","FRENTE Y CEJAS","額と眉","이마와 눈썹");
        add("ГЛАЗА И ВЗГЛЯД","EYES AND GAZE","眼睛与眼神","AUGEN UND BLICK","YEUX ET REGARD","OJOS Y MIRADA","目と視線","눈과 시선");
        add("НОС","NOSE","鼻子","NASE","NEZ","NARIZ","鼻","코");
        add("СКУЛЫ И ЩЁКИ","CHEEKBONES AND CHEEKS","颧骨与脸颊","WANGENKNOCHEN UND WANGEN","POMMETTES ET JOUES","PÓMULOS Y MEJILLAS","頬骨と頬","광대뼈와 볼");
        add("РОТ И ГУБЫ","MOUTH AND LIPS","嘴与嘴唇","MUND UND LIPPEN","BOUCHE ET LÈVRES","BOCA Y LABIOS","口と唇","입과 입술");
        add("ЧЕЛЮСТЬ И ПОДБОРОДОК","JAW AND CHIN","下颌与下巴","KIEFER UND KINN","MÂCHOIRE ET MENTON","MANDÍBULA Y BARBILLA","顎とあご先","턱과 턱끝");
        add("ГЛУБИНА И ПРОФИЛЬ","DEPTH AND PROFILE","深度与侧面轮廓","TIEFE UND PROFIL","PROFONDEUR ET PROFIL","PROFUNDIDAD Y PERFIL","奥行きと横顔","깊이와 측면");
    }
    private static void add(String key,String... values){ TRANSLATIONS.put(key,values); }
}