// 以矢量路径绘制各学科图形，离线不依赖外部图片服务。
export const Icon={props:['name'],template:`<svg aria-hidden="true" viewBox="0 0 24 24" width="19" height="19" stroke="currentColor" fill="none" stroke-width="1.75" stroke-linecap="round" stroke-linejoin="round"><path :d="paths[name]"/></svg>`,
 data(){return {paths:{
 grid:'M3 3h7v7H3zM14 3h7v7h-7zM3 14h7v7H3zM14 14h7v7h-7z',
 book:'M12 6Q7 3 2 5v14q5-2 10 1 5-3 10-1V5q-5-2-10 1v14',
 chart:'M3 3v18h18M8 16v-4m5 4V6m5 10V9',
 note:'M13 4H4v16h16v-9M10 14l1-4 8-8 3 3-8 8z',
 play:'M21 12a9 9 0 1 1-18 0 9 9 0 1 1 18 0M10 8l6 4-6 4z',
 user:'M16 7a4 4 0 1 1-8 0 4 4 0 1 1 8 0M4 21a8 7 0 0 1 16 0',
 logout:'M10 4H4v16h6m-1-8h12m-5-5 5 5-5 5',
 tick:'M4 12l5 5L20 6',search:'M17 10a7 7 0 1 1-14 0 7 7 0 1 1 14 0m-2 5 6 6',
 list:'M8 5h13M8 12h13M8 19h13M3 5h.5M3 12h.5M3 19h.5',
 clock:'M21 12a9 9 0 1 1-18 0 9 9 0 1 1 18 0M12 6v6l4 2',
 arrow:'M4 12h16m-6-6 6 6-6 6',back:'M20 12H4m6-6-6 6 6 6',
 down:'M12 3v12m-5-5 5 5 5-5M4 15v5h16v-5',plus:'M4 12h16M12 4v16'
 }}}}
export const Cover={props:['index'],data(){return {colors:[['#173958','#317f9b'],['#095453','#299d89'],['#413b76','#8074b7'],['#0d4e7f','#399bcb'],['#84442e','#d98759'],['#134865','#5a94ac']],codes:['SE','DS','MA','OC','DB','GIS']}},
 template:`<div class="cover" :style="{background:'linear-gradient(112deg,'+colors[index].join(',')+')'}">
 <span>HD · {{codes[index]}}</span>
 <svg viewBox="0 0 360 140" fill="none" stroke="white" stroke-width="1.4">
 <path v-for="n in 24" :d="'M'+(n*16)+' 0v140'" opacity=".06"/><path v-for="n in 9" :d="'M0 '+(n*16)+'h360'" opacity=".06"/>
 <g v-if="index===0" transform="translate(218,43)"><g v-for="i in [2,1,0]" :transform="'translate(0,'+(24*i)+')'"><path d="M-76 0L0 -32 76 0 0 32Z" :fill="['#84e4dd','#4cacc2','#347fa1'][i]"/><path d="M-50 2L0 23 52 1M-24 -10l25 -10 25 10-25 10Z" opacity=".9"/></g></g>
 <g v-if="index===1"><path d="M138 109L187 72 221 26 263 72 314 109M186 72l29 37M263 72l-11 37M188 72h75" stroke-width="2"/>
 <circle v-for="(p,i) in [[138,109],[187,72],[221,26],[263,72],[314,109],[215,109],[252,109]]" :cx="p[0]" :cy="p[1]" r="11" :fill="i===2?'#f8d987':'#87dcca'"/></g>
 <g v-if="index===2"><path d="M96 108H345M187 10V135M120 118L310 22" opacity=".8"/><path v-for="n in 12" :d="'M100 150 Q238 '+(-155+n*9)+' 335 155'" stroke="#dbd1ff"/><circle cx="256" cy="49" r="5" fill="#ffdf9f"/></g>
 <g v-if="index===3"><circle cx="245" cy="54" r="33" fill="#ffdea1" stroke="none"/><path v-for="n in 18" :d="'M-25 '+(60+n*5)+'q65 -32 123 0t125 0t155 0'" stroke="#97edf1"/></g>
 <g v-if="index===4" transform="translate(223,34)"><g v-for="i in [2,1,0]" :transform="'translate(0,'+(29*i)+')'"><path d="M-60 0v20a60 17 0 0 0 120 0v-20" fill="#d58b64"/><ellipse rx="60" ry="17" fill="#f5c89f"/><circle cx="43" cy="25" r="2" fill="white"/></g></g>
 <g v-if="index===5" transform="translate(215,70) rotate(-24)"><ellipse v-for="n in 16" :rx="n*7" :ry="n*4" :cx="n*2" stroke="#acf3ec"/><circle r="5" fill="#fbe199"/></g>
 </svg></div>`}
export const Sea={template:`<svg viewBox="0 0 600 500" preserveAspectRatio="xMidYMax slice" class="sea">
 <circle cx="418" cy="185" r="95" fill="#ffe5b2"/>
 <path fill="#88cdc9" d="M0 245L80 214 160 230 284 199 398 241 515 181 600 194V500H0"/>
 <path fill="#5499aa" d="M0 190L155 225 287 260 435 233 600 215V500H0"/>
 <path fill="#1c8493" d="M0 265H600V500H0z"/>
 <path v-for="n in 20" :d="'M'+(348+Math.sin(n*12)*44+n*2)+' '+(271+n*6)+'h'+(64+Math.sin(n*15)*38)" stroke="#ffe6af" stroke-width="3" opacity=".62"/>
 <path d="M0 300L100 271 160 292 290 376H0" fill="#134561"/>
 <path d="M113 286L128 128H167L181 300Z" fill="#fcf0d8"/><path d="M151 133h16l14 164-20-2" fill="#aecdd0"/>
 <path d="M124 166l46 15 3 29-51-17M119 225l57 18 3 30-63-20" fill="#e17851"/>
 <path d="M119 133h56v-9h-56zM124 101h46L147 80zM147 80V64M129 101v25h36v-25z" stroke="#133d54" stroke-width="5" fill="#174059"/><path d="M134 104h26v18h-26z" fill="#ffde83"/>
 <path d="M0 349 Q130 300 276 374T600 327V500H0" fill="#126279"/>
 <path d="M0 382Q162 456 335 381T600 402V500H0" fill="#103e5a"/>
 <path v-for="n in 12" :d="'M-20 '+(407+6*n)+'Q110 '+(491+5*n)+' 336 '+(413+5*n)+'T640 '+(453+5*n)" stroke="#79e4dd" opacity=".25" fill="none"/>
 <path d="M246 81q17-2 26 10 3-13 23-16M318 115q11-1 18 7 4-10 14-12M220 143q10 0 15 6 4-9 16-10" fill="none" stroke="#143e56" stroke-width="3"/>
 </svg>`}
