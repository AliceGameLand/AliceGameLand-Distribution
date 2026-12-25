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
    const ink='#203450', blue='#285fb2', gray='#536882'
    function box(x,y,w,h,color) {
        g.fillStyle=color
        g.fillRect(x,y,w,h)
    }
    function panel(x,y,w,h,color) {
        for(let i=0;i<3;i++) {
            const inset=i===0?3:1
            for(const row of [i,h-i-1]) box(x+inset,y+row,w-inset*2,1,color)
        }
        box(x,y+3,w,h-6,color)
    }
    function label(str,x,y,size,weight,color,maxWidth=153) {
        g.font=weight+' '+size+'px Alice'
        g.textAlign='center'
        g.fillStyle=color
        const m=g.measureText(str)
        g.fillText(str,x,Math.round((y+(m.actualBoundingBoxAscent-m.actualBoundingBoxDescent)/2)*4)/4,maxWidth)
    }
    const image=new Image()
    image.src='data:image/png;base64,'+icon
    await image.decode()
    start(184,184)
    panel(4,39,176,143,'#13233855')
    panel(4,35,176,143,'#fffcf2fa')
    g.drawImage(image,65,2,54,54)
    const group=name.includes(' ')?name.split(' ')[0]:''
    const title=name.slice(group.length).trim()
    if(group) label(group,92,66.6,10,730,blue)
    label(title,92,group?85.2:79.2,20,820,ink)
    save('card')
    if(!first) return files

    for(const id of ['join','settings','quit','cancel']){
        for(const state of ['','_hover','_disabled']){
            if(id!=='join' && state==='_disabled') continue
            const main=id==='join',hot=state==='_hover',cancel=id==='cancel'
            const w=main||cancel?148:71,h=main||cancel?22:18
            start(w,main?24:h)
            if(main) panel(0,2,w,h,'#153b72')
            panel(0,0,w,h,state==='_disabled'?'#94a3b8':main?(hot?'#174581':blue):(hot?'#d2e1f6':'#e8edf3'))
            if(main){
                label('서버 접속',68,11.6,11.8,690,'#fff',52)
                box(101,11,8,1,'#fff')
                for(let i=-3;i<=3;i++) box(108-Math.abs(i),11+i,1,1,'#fff')
            } else if(cancel) {
                label('접속 취소',74,11.6,10,690,ink)
            } else if(id==='settings'){
                label('설정',41,9.6,10,690,ink)
                for(const i of [-2,2]){
                    box(19,9+i,8,1,ink)
                    box(19+(i<0?5:1),8+i,2,3,ink)
                }
            } else {
                label('게임 종료',41,9.6,10,690,ink,46)
                box(10,5,1,5,ink); box(7,7,1,5,ink); box(13,7,1,5,ink); box(8,12,5,1,ink)
            }
            save(id+state)
        }
    }
    start(296,80)
    const stages=['서버에 연결하는 중','리소스팩 준비 중','리소스팩 적용 중','리소스팩 다운로드 중','지형 불러오는 중']
    const glyphs=[
        ['1111111111','1000000101','1111111111','0000000000','1111111111','1000000101','1111111111','0000110000','0011111100'],
        ['0001111000','0110000110','1110000111','1111111111','1000110001','1000110001','1000000001','1000000001','1111111111'],
        ['0000110000','0011111100','1111111111','0011111100','0000110000','0110000110','0011111100','1100110011','0011111100','0000110000'],
        ['0000110000','0000110000','0000110000','0100110010','0011111100','0001111000','0000110000','1000000001','1111111111'],
        ['0000000100','0000001110','0011001111','0111101111','1111111111','1111111111','1111111111','1111111111','1111111111']
    ]
    for(const [i,text] of stages.entries()){
        g.font='650 9.5px Alice'
        const w=g.measureText(text).width
        for(const centered of [false,true]){
            const left=centered?148+Math.round((148-w-15)/2):1
            const y=16*i+8
            glyphs[i].forEach((line,r)=>[...line].forEach((v,c)=>{
                if(v==='1') box(left+c,y-5+r,1,1,i===4 && r>5?'#719cdc':blue)
            }))
            label(text,left+15+w/2,y,9.5,650,'#354d70',102)
        }
    }
    save('loading')
    start(400,154)
    for(let i=0;i<=100;i++){
        g.font='760 10px Alice'
        const w=g.measureText(i+'%').width
        label(i+'%',39-w/2+i%10*40,7+Math.floor(i/10)*14,10,760,blue)
    }
    save('percent')
    start(148,40)
    for(const [i,colors] of [['#cddcf0','#e3edfa','#e3edfa'],['#4e9dff','#347ce8','#225bb8']].entries()){
        const y=1+i*10
        const fill=g.createLinearGradient(0,y,0,y+8)
        colors.forEach((color,j)=>fill.addColorStop(j/2,color))
        g.fillStyle=fill
        g.beginPath();g.roundRect(0,y,148,8,4);g.fill()
    }
    for(const [i,w] of [79,49].entries()){
        const y=21+i*10
        const shine=g.createLinearGradient(0,0,w,0)
        const colors=i?['#ffffff00','#adf0ff66','#ffffff00']:['#3b89f400','#387fe7','#205bb6','#51a7ff','#51a7ff00']
        colors.forEach((color,j)=>shine.addColorStop(j/(colors.length-1),color))
        g.fillStyle=shine
        g.beginPath();g.roundRect(0,y+.75,w,6.5,3.25);g.fill()
    }
    save('progress')
    start(148,60)
    for(const [i,text] of ['서버 확인 중…','서버 상태 확인 불가','멀티플레이 권한 확인 필요'].entries()){
        const y=i*12
        label(text,78.5,y+5.6,10,550,gray,132)
        box(Math.round(69.5-g.measureText(text).width/2),y+3,5,5,i?'#8994a5':'#eeab28')
    }
    for(let i=0;i<10;i++) label(String(i),i*7+3.5,41.6,10,550,gray,6)
    label('명 접속 중',21,53.6,10,550,gray,42)
    box(45,51,5,5,'#22aa72')
    save('status')
    return files
}
render().catch(e=>{ console.error(e);process.exitCode=1 })
