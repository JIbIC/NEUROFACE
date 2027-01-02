const reply = (data) => window.chrome.webview.postMessage(data);
try {
  const {FaceLandmarker,FilesetResolver} = await import("./vision_bundle.js");
  const files = await FilesetResolver.forVisionTasks(location.origin+"/wasm");
  const engine=await FaceLandmarker.createFromOptions(files,{
    baseOptions:{modelAssetPath:location.origin+"/face_landmarker.task",delegate:"CPU"},
    runningMode:"IMAGE",numFaces:1,minFaceDetectionConfidence:0.45,minFacePresenceConfidence:0.45
  });
  window.chrome.webview.addEventListener("message",async ({data})=>{
    try {
      const img=new Image();
      img.src="data:image/png;base64,"+data;
      await img.decode();
      const mesh=engine.detect(img).faceLandmarks[0];
      reply({xy:mesh?mesh.slice(0,468).flatMap(p=>[p.x*img.width,p.y*img.height]):[]});
    } catch (e) { reply({error:String(e).slice(0,200)}); }
  });
  reply({ready:true});
} catch(e) { reply({error:String(e).slice(0,200)}); }
