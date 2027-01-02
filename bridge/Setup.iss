[Setup]
AppId=JIbIC.FaceStudioBridge
AppName=inZOI Face Studio Bridge
AppVersion=2.0.0
DefaultDirName={localappdata}\Programs\FaceStudioBridge
PrivilegesRequired=lowest
DisableProgramGroupPage=yes
SetupIconFile=studio.ico
UninstallDisplayIcon={app}\FaceStudioBridge.exe
OutputBaseFilename=FaceStudioBridge-Setup-x64
OutputDir=installer
WizardStyle=modern
Compression=lzma2/fast
ArchitecturesAllowed=x64compatible
ArchitecturesInstallIn64BitMode=x64compatible
CloseApplications=yes
[Tasks]
Name: "desktopicon"; Description: "Create a desktop shortcut"
[Files]
Source: "publish\*"; DestDir: "{app}"; Flags: ignoreversion recursesubdirs createallsubdirs
[Icons]
Name: "{autoprograms}\inZOI Face Studio Bridge"; Filename: "{app}\FaceStudioBridge.exe"
Name: "{autodesktop}\inZOI Face Studio Bridge"; Filename: "{app}\FaceStudioBridge.exe"; Tasks: desktopicon
[Run]
Filename: "{app}\FaceStudioBridge.exe"; Flags: nowait postinstall skipifsilent
Filename: "{app}\FaceStudioBridge.exe"; Parameters: "--tray"; Flags: nowait skipifnotsilent
[Registry]
Root: HKCU; Subkey: "Software\Microsoft\Windows\CurrentVersion\Run"; ValueType: none; ValueName: "FaceStudioBridge"; Flags: uninstallDeleteValue
