(()=>{
  const canvas=document.getElementById('campusCanvas');
  const video=document.getElementById('campusVideo');
  const context=canvas&&canvas.getContext('2d');
  if(!canvas||!video||!context)return;
  const width=canvas.width,height=canvas.height;
  const reducedMotion=window.matchMedia('(prefers-reduced-motion: reduce)').matches;
  let frame=0;
  const draw=()=>{
    const sky=context.createLinearGradient(0,0,0,height);
    sky.addColorStop(0,'#32101f');
    sky.addColorStop(1,'#a85b68');
    context.fillStyle=sky;
    context.fillRect(0,0,width,height);
    context.fillStyle='#edc879';
    context.beginPath();
    context.arc(520,60,27,0,Math.PI*2);
    context.fill();
    context.fillStyle='#4b2534';
    [[0,94,142,126],[146,70,152,150],[310,100,123,120],[445,82,195,138]].forEach(([x,y,w,h],index)=>{
      context.fillRect(x,y,w,h);
      context.fillStyle='#f3d9a2';
      for(let row=0;row<3;row++)for(let col=0;col<4;col++){
        context.globalAlpha=.55+.35*Math.sin(frame/18+row+col+index);
        context.fillRect(x+15+col*28,y+15+row*27,9,10);
      }
      context.globalAlpha=1;
      context.fillStyle='#4b2534';
    });
    context.fillStyle='#39202b';
    context.fillRect(0,188,width,32);
    context.fillStyle='#d5b777';
    for(let i=0;i<7;i++)context.fillRect((i*115-frame*2)%(width+30),202,48,3);
    const busX=(frame*2.1)%(width+110)-100;
    context.fillStyle='#f1d28d';
    context.beginPath();
    context.rect(busX,164,92,29);
    context.fill();
    context.fillStyle='#6b3044';
    for(let i=0;i<4;i++)context.fillRect(busX+9+i*18,170,13,9);
    context.fillStyle='#28202a';
    [busX+20,busX+72].forEach(x=>{context.beginPath();context.arc(x,194,6,0,Math.PI*2);context.fill()});
    frame++;
    if(!reducedMotion)requestAnimationFrame(draw);
  };
  draw();
  if(typeof canvas.captureStream==='function'){
    video.srcObject=canvas.captureStream(20);
    video.play().then(()=>{video.hidden=false;canvas.hidden=true}).catch(()=>{video.hidden=true;canvas.hidden=false});
  }
})();
