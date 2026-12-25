/* Regenerate committed GUI textures with playwright-core, Chrome and the launcher font.
   node render.cjs path/to/PretendardVariable.woff2 */
const fs = require('node:fs')
const path = require('node:path')
const { chromium } = require('playwright-core')
const font = fs.readFileSync(process.argv[2]).toString('base64')
const icons = require('./icons.json')
const servers = require('../../distribution.json').servers
const common = 'resources/assets/alicemenu/textures'
fs.mkdirSync(common, {recursive:true})
fs.mkdirSync('cards', {recursive:true})

async function render() {
    const browser = await chromium.launch({channel:'chrome'})
    try {
        const page = await browser.newPage()
        await page.evaluate(async data => {
            const face = new FontFace('Alice', 'url(data:font/woff2;base64,'+data+')', {weight:'100 900'})
            document.fonts.add(await face.load())
        }, font)
        for (const [index,server] of servers.entries()) {
            const icon = fs.readFileSync(path.join('icons',icons[server.id])).toString('base64')
            const files = await page.evaluate(draw, {name:server.name.replace('다이아몬드 대결','다이아 대결'), icon, first:index===0})
            for (const [key,url] of Object.entries(files)) {
                const dest = key==='card' ? 'cards/'+server.id+'.png' : common+'/'+key+'.png'
                fs.writeFileSync(dest,Buffer.from(url.split(',')[1],'base64'))
            }
        }
    } finally { await browser.close() }
}

async function draw({name,icon,first}) {
    const files = {}
    let g
    function start(w,h) {
        const c = document.createElement('canvas')
        c.width=w*4; c.height=h*4
        g=c.getContext('2d')
        g.scale(4,4)
        g.imageSmoothingQuality='high'
    }
    function save(id) { files[id]=g.canvas.toDataURL() }
    function box(x,y,w,h,r,color) {
        g.fillStyle=color; g.beginPath(); g.roundRect(x,y,w,h,r); g.fill()
    }
    function gradient(y,h,a,b) {
        const v=g.createLinearGradient(0,y,0,y+h)
        v.addColorStop(0,a); v.addColorStop(1,b); return v
    }
    function label(s,x,y,size,weight,color,spacing=0) {
        g.font=weight+' '+size+'px Alice'
        g.letterSpacing=spacing+'px'
        g.textAlign='center'; g.fillStyle=color
        const metrics=g.measureText(s)
        g.fillText(s,x,y+(metrics.actualBoundingBoxAscent-metrics.actualBoundingBoxDescent)/2)
    }
    const image = new Image()
    image.src='data:image/png;base64,'+icon
    await image.decode()
    start(184,184)
    g.shadowColor='#05183166';g.shadowOffsetY=11;g.shadowBlur=23
    box(8,26,168,149,9,'#fff')
    g.shadowColor='transparent'
    g.save()
    box(8,25,168,149,9,'#fcfdff');g.clip()
    box(8,25,168,109,0,gradient(25,40,'#cde6ff','#fcfdff'))
    // Three ridges and stepped clouds keep the header legible at low GUI scales.
    for(const side of [0,1]){
        g.save()
        if(side){g.translate(184,3);g.scale(-1,1)}
        for(const [x,y,w] of [[14,37,19],[34,31,13],[53,42,8]]){
            box(x,y,w,1.8,0,'#ffffffb0');box(x+w*.25,y-2,w*.48,2,0,'#ffffffb0')
        }
        for(let layer=0;layer<3;layer++){
            for(let i=0;i<38;i++){
                const top=43+layer*5+Math.floor(i*.48+4*Math.sin(i*.33+layer*2+side))*1.4
                box(8+i*2,top,2,30,0,['#b4d4f5','#93bee9','#77aade'][layer])
            }
        }
        for(const [x,y,h] of [[10,47,13],[19,50,9],[26,52,12],[40,55,8],[47,53,6]]){
            for(let j=0;j<h;j++) {
                const r=Math.floor(j*.36)
                box(x-r,y+j,2*r+1,1,0,'#6399d3')
            }
        }
        g.restore()
    }
    box(8,42,168,25,0,gradient(42,23,'#fcfdff00','#fcfdff'))
    box(8,66,168,95,0,'#fcfdff')
    g.restore()
    g.shadowColor='#18376540'; g.shadowOffsetY=6;g.shadowBlur=10
    g.drawImage(image,67,4,50,50)
    g.shadowColor='transparent'
    const group=name.includes(' ')?name.split(' ')[0]:''
    const title=name.slice(group.length).trim()
    if(group) label(group,92,61.5,7,730,'#376bc3',.55)
    label(title,92,group?77:73,16,820,'#162a47',-.45)
    save('card')
    if(!first)return files
    for(const id of ['join','settings','quit']){
        for(const state of ['','_hover','_disabled']){
            if(id!=='join' && state==='_disabled') continue
            const main=id==='join', hot=state==='_hover', disabled=state==='_disabled'
            const w=main?140:67,h=main?24:20
            start(w,h)
            if(main){
                box(0,1,w,h-1,5,disabled?'#99a6b8':'#174ebc')
                box(0,0,w,h-1.5,5,gradient(0,h,disabled?'#b2bdcc':hot?'#538ffa':'#4083fa',disabled?'#96a3b4':hot?'#306ef3':'#2463df'))
            } else box(0,0,w,h,4.5,hot?'#dceaff':'#edf2fa')
            const c=main?'#fff':'#324965'
            label(main?'서버 접속':id==='settings'?'설정':'게임 종료',main?64:39,main?11.25:10,main?9:7.5,690,c,-.1)
            g.strokeStyle=c;g.lineWidth=.85;g.lineCap='round';g.lineJoin='round'
            g.translate(main?90:id==='settings'?21:13,main?11.25:10)
            if(main) g.stroke(new Path2D('M-3 0H3 M0 -3L3 0L0 3'))
            else if(id==='settings'){
                g.stroke(new Path2D('M-3 -2 H0 M2 -2 H3 M-3 2 H-2 M0 2 H3'))
                for(const [x,y] of [[1,-2],[-1,2]]){g.beginPath();g.arc(x,y,1,0,Math.PI*2);g.stroke()}
            } else {
                g.beginPath();g.arc(0,.4,3,-.95,Math.PI+.95);g.stroke()
                g.stroke(new Path2D('M0 -3.6V0'))
            }
            save(id+state)
        }
    }
    start(100,50)
    for(const [i,s] of ['서버 확인 중','서버 상태 확인 불가','멀티플레이 권한 확인 필요'].entries()){
        const y=i*10+5
        const width=[32,51,70][i]
        box(50-width/2-6,y-1.5,3,3,1.5,i?'#95a5b7':'#ecae37')
        label(s,53,y,6.8,550,'#61748c')
    }
    for(let i=0;i<10;i++)label(String(i),i*5+2.5,35,7,650,'#46627b')
    label('명 접속 중',15,45,6.8,570,'#536982')
    box(32,43,4,4,2,'#20b881')
    save('status')
    return files
}
render().catch(e=>{ console.error(e);process.exitCode=1 })
