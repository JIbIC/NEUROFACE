const reply = (data) => window.chrome.webview.postMessage(data);
try {
  const {FaceLandmarker,FilesetResolver} = await import("./vision_bundle.js");
  const files = await FilesetResolver.forVisionTasks(location.origin+"/wasm");
  const engine=await FaceLandmarker.createFromOptions(files,{
    baseOptions:{modelAssetPath:location.origin+"/face_landmarker.task",delegate:"CPU"},
    runningMode:"IMAGE",numFaces:1,minFaceDetectionConfidence:0.45,minFacePresenceConfidence:0.45
  });
  window.measureFrame=(width,height,base64)=>{
    try{
      const data=atob(base64), rgba=new Uint8ClampedArray(data.length);
      for(let i=0;i<data.length;i++)rgba[i]=data.charCodeAt(i);
      const mesh=engine.detect(new ImageData(rgba,width,height)).faceLandmarks[0];
      return {xy:mesh?mesh.slice(0,468).flatMap(p=>[p.x*width,p.y*height]):[]};
    }catch(e){return {error:String(e).slice(0,200)};}
  };
  reply({ready:true});
} catch(e) { reply({error:String(e).slice(0,200)}); }
