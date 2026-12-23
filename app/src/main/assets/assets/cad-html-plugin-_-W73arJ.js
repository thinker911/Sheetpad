import{n as e}from"./rolldown-runtime-BLXQ4ufn.js";import{$ as t,$i as n,Bn as r,Br as i,D as a,En as o,Fr as s,Gi as c,Gn as l,Hn as u,Hr as d,I as f,Ii as p,Ir as m,Ja as h,Ka as g,Kn as _,Kr as v,Li as y,Lr as b,Lt as x,Mi as S,Nr as C,Pr as w,Qa as T,Qn as E,Ri as ee,Un as D,Vn as O,Vr as k,Xn as A,Xr as j,Y as M,Ya as N,Yi as P,Yn as te,Za as F,Zn as ne,Zr as re,br as I,bt as L,co as ie,cr as ae,dr as oe,fn as se,fo as R,fr as ce,go as le,hr as z,ji as ue,jr as de,kr as fe,kt as pe,lr as me,mo as he,mr as ge,ni as _e,oo as et,pr as tt,qn as nt,qr as rt,si as it,so as at,sr as ot,t as st,ti as ct,u as lt,ur as ut,vr as dt,zn as ft,zr as pt}from"./cad-simple-viewer-OGadvQHU.js";var B=Uint8Array,V=Uint16Array,mt=Int32Array,ht=new B([0,0,0,0,0,0,0,0,1,1,1,1,2,2,2,2,3,3,3,3,4,4,4,4,5,5,5,5,0,0,0,0]),gt=new B([0,0,0,0,1,1,2,2,3,3,4,4,5,5,6,6,7,7,8,8,9,9,10,10,11,11,12,12,13,13,0,0]),_t=new B([16,17,18,0,8,7,9,6,10,5,11,4,12,3,13,2,14,1,15]),en=function(e,t){for(var n=new V(31),r=0;r<31;++r)n[r]=t+=1<<e[r-1];for(var i=new mt(n[30]),r=1;r<30;++r)for(var a=n[r];a<n[r+1];++a)i[a]=a-n[r]<<5|r;return{b:n,r:i}},tn=en(ht,2),nn=tn.b,rn=tn.r;nn[28]=258,rn[258]=28;var an=en(gt,0);an.b;for(var on=an.r,sn=new V(32768),H=0;H<32768;++H){var U=(H&43690)>>1|(H&21845)<<1;U=(U&52428)>>2|(U&13107)<<2,U=(U&61680)>>4|(U&3855)<<4,sn[H]=((U&65280)>>8|(U&255)<<8)>>1}for(var cn=(function(e,t,n){for(var r=e.length,i=0,a=new V(t);i<r;++i)e[i]&&++a[e[i]-1];var o=new V(t);for(i=1;i<t;++i)o[i]=o[i-1]+a[i-1]<<1;var s;if(n){s=new V(1<<t);var c=15-t;for(i=0;i<r;++i)if(e[i])for(var l=i<<4|e[i],u=t-e[i],d=o[e[i]-1]++<<u,f=d|(1<<u)-1;d<=f;++d)s[sn[d]>>c]=l}else for(s=new V(r),i=0;i<r;++i)e[i]&&(s[i]=sn[o[e[i]-1]++]>>15-e[i]);return s}),W=new B(288),H=0;H<144;++H)W[H]=8;for(var H=144;H<256;++H)W[H]=9;for(var H=256;H<280;++H)W[H]=7;for(var H=280;H<288;++H)W[H]=8;for(var ln=new B(32),H=0;H<32;++H)ln[H]=5;var un=cn(W,9,0),dn=cn(ln,5,0),fn=function(e){return(e+7)/8|0},pn=function(e,t,n){return(t==null||t<0)&&(t=0),(n==null||n>e.length)&&(n=e.length),new B(e.subarray(t,n))},mn=[`unexpected EOF`,`invalid block type`,`invalid length/literal`,`invalid distance`,`stream finished`,`no stream handler`,,`no callback`,`invalid UTF-8 data`,`extra field too long`,`date not in range 1980-2099`,`filename too long`,`stream finishing`,`invalid zip data`],hn=function(e,t,n){var r=Error(t||mn[e]);if(r.code=e,Error.captureStackTrace&&Error.captureStackTrace(r,hn),!n)throw r;return r},G=function(e,t,n){n<<=t&7;var r=t/8|0;e[r]|=n,e[r+1]|=n>>8},gn=function(e,t,n){n<<=t&7;var r=t/8|0;e[r]|=n,e[r+1]|=n>>8,e[r+2]|=n>>16},_n=function(e,t){for(var n=[],r=0;r<e.length;++r)e[r]&&n.push({s:r,f:e[r]});var i=n.length,a=n.slice();if(!i)return{t:or,l:0};if(i==1){var o=new B(n[0].s+1);return o[n[0].s]=1,{t:o,l:1}}n.sort(function(e,t){return e.f-t.f}),n.push({s:-1,f:25001});var s=n[0],c=n[1],l=0,u=1,d=2;for(n[0]={s:-1,f:s.f+c.f,l:s,r:c};u!=i-1;)s=n[n[l].f<n[d].f?l++:d++],c=n[l!=u&&n[l].f<n[d].f?l++:d++],n[u++]={s:-1,f:s.f+c.f,l:s,r:c};for(var f=a[0].s,r=1;r<i;++r)a[r].s>f&&(f=a[r].s);var p=new V(f+1),m=er(n[u-1],p,0);if(m>t){var r=0,h=0,g=m-t,_=1<<g;for(a.sort(function(e,t){return p[t.s]-p[e.s]||e.f-t.f});r<i;++r){var v=a[r].s;if(p[v]>t)h+=_-(1<<m-p[v]),p[v]=t;else break}for(h>>=g;h>0;){var y=a[r].s;p[y]<t?h-=1<<t-p[y]++-1:++r}for(;r>=0&&h;--r){var b=a[r].s;p[b]==t&&(--p[b],++h)}m=t}return{t:new B(p),l:m}},er=function(e,t,n){return e.s==-1?Math.max(er(e.l,t,n+1),er(e.r,t,n+1)):t[e.s]=n},tr=function(e){for(var t=e.length;t&&!e[--t];);for(var n=new V(++t),r=0,i=e[0],a=1,o=function(e){n[r++]=e},s=1;s<=t;++s)if(e[s]==i&&s!=t)++a;else{if(!i&&a>2){for(;a>138;a-=138)o(32754);a>2&&(o(a>10?a-11<<5|28690:a-3<<5|12305),a=0)}else if(a>3){for(o(i),--a;a>6;a-=6)o(8304);a>2&&(o(a-3<<5|8208),a=0)}for(;a--;)o(i);a=1,i=e[s]}return{c:n.subarray(0,r),n:t}},nr=function(e,t){for(var n=0,r=0;r<t.length;++r)n+=e[r]*t[r];return n},rr=function(e,t,n){var r=n.length,i=fn(t+2);e[i]=r&255,e[i+1]=r>>8,e[i+2]=e[i]^255,e[i+3]=e[i+1]^255;for(var a=0;a<r;++a)e[i+a+4]=n[a];return(i+4+r)*8},ir=function(e,t,n,r,i,a,o,s,c,l,u){G(t,u++,n),++i[256];for(var d=_n(i,15),f=d.t,p=d.l,m=_n(a,15),h=m.t,g=m.l,_=tr(f),v=_.c,y=_.n,b=tr(h),x=b.c,S=b.n,C=new V(19),w=0;w<v.length;++w)++C[v[w]&31];for(var w=0;w<x.length;++w)++C[x[w]&31];for(var T=_n(C,7),E=T.t,ee=T.l,D=19;D>4&&!E[_t[D-1]];--D);var O=l+5<<3,k=nr(i,W)+nr(a,ln)+o,A=nr(i,f)+nr(a,h)+o+14+3*D+nr(C,E)+2*C[16]+3*C[17]+7*C[18];if(c>=0&&O<=k&&O<=A)return rr(t,u,e.subarray(c,c+l));var j,M,N,P;if(G(t,u,1+(A<k)),u+=2,A<k){j=cn(f,p,0),M=f,N=cn(h,g,0),P=h;var te=cn(E,ee,0);G(t,u,y-257),G(t,u+5,S-1),G(t,u+10,D-4),u+=14;for(var w=0;w<D;++w)G(t,u+3*w,E[_t[w]]);u+=3*D;for(var F=[v,x],ne=0;ne<2;++ne)for(var re=F[ne],w=0;w<re.length;++w){var I=re[w]&31;G(t,u,te[I]),u+=E[I],I>15&&(G(t,u,re[w]>>5&127),u+=re[w]>>12)}}else j=un,M=W,N=dn,P=ln;for(var w=0;w<s;++w){var L=r[w];if(L>255){var I=L>>18&31;gn(t,u,j[I+257]),u+=M[I+257],I>7&&(G(t,u,L>>23&31),u+=ht[I]);var ie=L&31;gn(t,u,N[ie]),u+=P[ie],ie>3&&(gn(t,u,L>>5&8191),u+=gt[ie])}else gn(t,u,j[L]),u+=M[L]}return gn(t,u,j[256]),u+M[256]},ar=new mt([65540,131080,131088,131104,262176,1048704,1048832,2114560,2117632]),or=new B(0),sr=function(e,t,n,r,i,a){var o=a.z||e.length,s=new B(r+o+5*(1+Math.ceil(o/7e3))+i),c=s.subarray(r,s.length-i),l=a.l,u=(a.r||0)&7;if(t){u&&(c[0]=a.r>>3);for(var d=ar[t-1],f=d>>13,p=d&8191,m=(1<<n)-1,h=a.p||new V(32768),g=a.h||new V(m+1),_=Math.ceil(n/3),v=2*_,y=function(t){return(e[t]^e[t+1]<<_^e[t+2]<<v)&m},b=new mt(25e3),x=new V(288),S=new V(32),C=0,w=0,T=a.i||0,E=0,ee=a.w||0,D=0;T+2<o;++T){var O=y(T),k=T&32767,A=g[O];if(h[k]=A,g[O]=k,ee<=T){var j=o-T;if((C>7e3||E>24576)&&(j>423||!l)){u=ir(e,c,0,b,x,S,w,E,D,T-D,u),E=C=w=0,D=T;for(var M=0;M<286;++M)x[M]=0;for(var M=0;M<30;++M)S[M]=0}var N=2,P=0,te=p,F=k-A&32767;if(j>2&&O==y(T-F))for(var ne=Math.min(f,j)-1,re=Math.min(32767,T),I=Math.min(258,j);F<=re&&--te&&k!=A;){if(e[T+N]==e[T+N-F]){for(var L=0;L<I&&e[T+L]==e[T+L-F];++L);if(L>N){if(N=L,P=F,L>ne)break;for(var ie=Math.min(F,L-2),ae=0,M=0;M<ie;++M){var oe=T-F+M&32767,se=oe-h[oe]&32767;se>ae&&(ae=se,A=oe)}}}k=A,A=h[k],F+=k-A&32767}if(P){b[E++]=268435456|rn[N]<<18|on[P];var R=rn[N]&31,ce=on[P]&31;w+=ht[R]+gt[ce],++x[257+R],++S[ce],ee=T+N,++C}else b[E++]=e[T],++x[e[T]]}}for(T=Math.max(T,ee);T<o;++T)b[E++]=e[T],++x[e[T]];u=ir(e,c,l,b,x,S,w,E,D,T-D,u),l||(a.r=u&7|c[u/8|0]<<3,u-=7,a.h=g,a.p=h,a.i=T,a.w=ee)}else{for(var T=a.w||0;T<o+l;T+=65535){var le=T+65535;le>=o&&(c[u/8|0]=l,le=o),u=rr(c,u+1,e.subarray(T,le))}a.i=o}return pn(s,0,r+fn(u)+i)},cr=(function(){for(var e=new Int32Array(256),t=0;t<256;++t){for(var n=t,r=9;--r;)n=(n&1&&-306674912)^n>>>1;e[t]=n}return e})(),lr=function(){var e=-1;return{p:function(t){for(var n=e,r=0;r<t.length;++r)n=cr[n&255^t[r]]^n>>>8;e=n},d:function(){return~e}}},ur=function(e,t,n,r,i){if(!i&&(i={l:1},t.dictionary)){var a=t.dictionary.subarray(-32768),o=new B(a.length+e.length);o.set(a),o.set(e,a.length),e=o,i.w=a.length}return sr(e,t.level==null?6:t.level,t.mem==null?i.l?Math.ceil(Math.max(8,Math.min(13,Math.log(e.length)))*1.5):20:12+t.mem,n,r,i)},dr=function(e,t){var n={};for(var r in e)n[r]=e[r];for(var r in t)n[r]=t[r];return n},K=function(e,t,n){for(;n;++t)e[t]=n,n>>>=8},fr=function(e,t){var n=t.filename;if(e[0]=31,e[1]=139,e[2]=8,e[8]=t.level<2?4:t.level==9?2:0,e[9]=3,t.mtime!=0&&K(e,4,Math.floor(new Date(t.mtime||Date.now())/1e3)),n){e[3]=8;for(var r=0;r<=n.length;++r)e[r+10]=n.charCodeAt(r)}},pr=function(e){return 10+(e.filename?e.filename.length+1:0)};function mr(e,t){return ur(e,t||{},0,0)}function hr(e,t){t||(t={});var n=lr(),r=e.length;n.p(e);var i=ur(e,t,pr(t),8),a=i.length;return fr(i,t),K(i,a-8,n.d()),K(i,a-4,r),i}var gr=function(e,t,n,r){for(var i in e){var a=e[i],o=t+i,s=r;Array.isArray(a)&&(s=dr(r,a[1]),a=a[0]),a instanceof B?n[o]=[a,s]:(n[o+=`/`]=[new B(0),s],gr(a,o,n,r))}},_r=typeof TextEncoder<`u`&&new TextEncoder,ei=typeof TextDecoder<`u`&&new TextDecoder;try{ei.decode(or,{stream:!0})}catch{}function ti(e,t){var n;if(_r)return _r.encode(e);for(var r=e.length,i=new B(e.length+(e.length>>1)),a=0,o=function(e){i[a++]=e},n=0;n<r;++n){if(a+5>i.length){var s=new B(a+8+(r-n<<1));s.set(i),i=s}var c=e.charCodeAt(n);c<128||t?o(c):c<2048?(o(192|c>>6),o(128|c&63)):c>55295&&c<57344?(c=65536+(c&0xffc00)|e.charCodeAt(++n)&1023,o(240|c>>18),o(128|c>>12&63),o(128|c>>6&63),o(128|c&63)):(o(224|c>>12),o(128|c>>6&63),o(128|c&63))}return pn(i,0,a)}var ni=function(e){var t=0;if(e)for(var n in e){var r=e[n].length;r>65535&&hn(9),t+=r+4}return t},ri=function(e,t,n,r,i,a,o,s){var c=r.length,l=n.extra,u=s&&s.length,d=ni(l);K(e,t,o==null?67324752:33639248),t+=4,o!=null&&(e[t++]=20,e[t++]=n.os),e[t]=20,t+=2,e[t++]=n.flag<<1|(a<0&&8),e[t++]=i&&8,e[t++]=n.compression&255,e[t++]=n.compression>>8;var f=new Date(n.mtime==null?Date.now():n.mtime),p=f.getFullYear()-1980;if((p<0||p>119)&&hn(10),K(e,t,p<<25|f.getMonth()+1<<21|f.getDate()<<16|f.getHours()<<11|f.getMinutes()<<5|f.getSeconds()>>1),t+=4,a!=-1&&(K(e,t,n.crc),K(e,t+4,a<0?-a-2:a),K(e,t+8,n.size)),K(e,t+12,c),K(e,t+14,d),t+=16,o!=null&&(K(e,t,u),K(e,t+6,n.attrs),K(e,t+10,o),t+=14),e.set(r,t),t+=c,d)for(var m in l){var h=l[m],g=h.length;K(e,t,+m),K(e,t+2,g),e.set(h,t+4),t+=4+g}return u&&(e.set(s,t),t+=u),t},ii=function(e,t,n,r,i){K(e,t,0x6054b50),K(e,t+8,n),K(e,t+10,n),K(e,t+12,r),K(e,t+16,i)};function ai(e,t){t||(t={});var n={},r=[];gr(e,``,n,t);var i=0,a=0;for(var o in n){var s=n[o],c=s[0],l=s[1],u=l.level==0?0:8,d=ti(o),f=d.length,p=l.comment,m=p&&ti(p),h=m&&m.length,g=ni(l.extra);f>65535&&hn(11);var _=u?mr(c,l):c,v=_.length,y=lr();y.p(c),r.push(dr(l,{size:c.length,crc:y.d(),c:_,f:d,m,u:f!=o.length||m&&p.length!=h,o:i,compression:u})),i+=30+f+g+v,a+=76+2*(f+g)+(h||0)+v}for(var b=new B(a+22),x=i,S=a-i,C=0;C<r.length;++C){var d=r[C];ri(b,d.o,d,d.f,d.u,d.c.length);var w=30+d.f.length+ni(d.extra);b.set(d.c,d.o+w),ri(b,i,d,d.f,d.u,d.c.length,d.o,d.m),i+=16+w+(d.m?d.m.length:0)}return ii(b,i,r.length,S,x),b}var oi=class{constructor(){this.chunks=[],this.length=0}writeU8(e){let t=new Uint8Array(1);t[0]=e&255,this.chunks.push(t),this.length+=1}writeU32(e){let t=new Uint8Array(4);new DataView(t.buffer).setUint32(0,e>>>0,!0),this.chunks.push(t),this.length+=4}writeI32(e){let t=new Uint8Array(4);new DataView(t.buffer).setInt32(0,e|0,!0),this.chunks.push(t),this.length+=4}writeF32(e){let t=new Uint8Array(4);new DataView(t.buffer).setFloat32(0,e,!0),this.chunks.push(t),this.length+=4}writeF64(e){let t=new Uint8Array(8);new DataView(t.buffer).setFloat64(0,e,!0),this.chunks.push(t),this.length+=8}writeBytes(e){this.chunks.push(e),this.length+=e.length}writeString(e){let t=ti(e);this.writeU32(t.length),this.writeBytes(t)}writeJson(e){this.writeString(JSON.stringify(e))}writeFloat32Array(e){this.alignTo(4);let t=new Uint8Array(e.buffer,e.byteOffset,e.byteLength);this.writeU32(t.length),this.writeBytes(t)}writeUint32Array(e){this.alignTo(4);let t=new Uint8Array(e.buffer,e.byteOffset,e.byteLength);this.writeU32(t.length),this.writeBytes(t)}alignTo(e){let t=this.length%e;if(t===0)return;let n=e-t;for(let e=0;e<n;e++)this.writeU8(0)}toUint8Array(){let e=new Uint8Array(this.length),t=0;for(let n of this.chunks)e.set(n,t),t+=n.length;return e}},si=`gzip`;function ci(e){return{bytes:hr(e),compression:si}}async function li(e){if(typeof CompressionStream>`u`)return ci(e);try{let t=new Uint8Array(e.byteLength);t.set(e);let n=new Blob([t]).stream().pipeThrough(new CompressionStream(`gzip`));return{bytes:new Uint8Array(await new Response(n).arrayBuffer()),compression:si}}catch{return ci(e)}}var ui=`0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz!#$%()*+,-.;=?@[]^_{|}~`,di=new Int16Array(128).fill(-1);for(let e=0;e<85;e++)di[ui.charCodeAt(e)]=e;function fi(e,t){return t===`base85`?pi(e):gi(e)}function pi(e){let t=e.length;if(t===0)return``;let n=t+(4-t%4)%4,r=[];for(let i=0;i<n;i+=4){let n=e[i]??0,a=i+1<t?e[i+1]:0,o=i+2<t?e[i+2]:0,s=i+3<t?e[i+3]:0,c=(n<<24>>>0)+(a<<16)+(o<<8)+s,l=[,,,,,];for(let e=4;e>=0;e--)l[e]=c%85,c=c/85|0;for(let e=0;e<5;e++)r.push(ui[l[e]])}let i=Math.ceil(t*5/4);return r.slice(0,i).join(``)}function mi(e){let t=e.replace(/\s+/g,``),n=t.length;if(n===0)return new Uint8Array;let r=Math.floor(n*4/5),i=n+(5-n%5)%5,a=new Uint8Array(i/5*4),o=0;for(let e=0;e<i;e+=5){let r=0;for(let i=0;i<5;i++){let a=e+i<n?hi(t.charCodeAt(e+i)):84;r=r*85+a}a[o++]=r>>>24&255,a[o++]=r>>>16&255,a[o++]=r>>>8&255,a[o++]=r&255}return a.subarray(0,r)}function hi(e){if(e<0||e>=di.length)throw Error(`Invalid base85 character`);let t=di[e];if(t<0)throw Error(`Invalid base85 character`);return t}function gi(e){let t=``;for(let n=0;n<e.length;n++)t+=String.fromCharCode(e[n]);return btoa(t)}function _i(e){let t=atob(e),n=new Uint8Array(t.length);for(let e=0;e<t.length;e++)n[e]=t.charCodeAt(e);return n}function ea(e){let t=256+e.positions.byteLength;return e.indices&&(t+=e.indices.byteLength),e.lineDistances&&(t+=e.lineDistances.byteLength),e.linePattern&&(t+=64+e.linePattern.pattern.length*8),t}function ta(e){let t=256+e.positions.byteLength;return e.indices&&(t+=e.indices.byteLength),e.gradientPositions&&(t+=e.gradientPositions.byteLength),e.uvs&&(t+=e.uvs.byteLength),e.texture&&(t+=e.texture.bytes.byteLength+64),e.hatchPattern&&(t+=128),e.gradientFill&&(t+=64),t}function na(e,t){e.writeString(t.layer),e.writeU32(t.color>>>0),e.writeF64(t.offset[0]),e.writeF64(t.offset[1]),e.writeF64(t.offset[2]),e.writeFloat32Array(t.positions);let n=0;t.indices&&t.indices.length>0&&(n|=1),t.linePattern&&(n|=2),t.lineDistances&&t.lineDistances.length>0&&(n|=4),t.lineWidth!=null&&t.lineWidth>0&&(n|=8),t.renderOrder!=null&&t.renderOrder!==0&&(n|=16),t.excludeFromOsnap&&(n|=32),e.writeU8(n),n&1&&e.writeUint32Array(t.indices),n&2&&e.writeJson(t.linePattern),n&4&&e.writeFloat32Array(t.lineDistances),n&8&&e.writeF32(t.lineWidth),n&16&&e.writeI32(t.renderOrder)}function ra(e,t){e.writeString(t.layer),e.writeU32(t.color>>>0),e.writeF64(t.offset[0]),e.writeF64(t.offset[1]),e.writeF64(t.offset[2]),e.writeFloat32Array(t.positions);let n=0;t.indices&&t.indices.length>0&&(n|=1),t.hatchPattern&&(n|=2),t.gradientFill&&(n|=4),t.gradientPositions&&t.gradientPositions.length>0&&(n|=8),t.side!=null&&(n|=16),t.points&&(n|=32),t.renderOrder!=null&&t.renderOrder!==0&&(n|=64),t.texture&&t.texture.bytes.length>0&&t.uvs&&t.uvs.length>=2&&(n|=128),e.writeU8(n),n&1&&e.writeUint32Array(t.indices),n&2&&e.writeJson(t.hatchPattern),n&4&&e.writeJson(t.gradientFill),n&8&&e.writeFloat32Array(t.gradientPositions),n&16&&e.writeU8(t.side),n&64&&e.writeI32(t.renderOrder),n&128&&(e.writeFloat32Array(t.uvs),e.writeString(t.texture.mimeType||`image/png`),e.writeU32(t.texture.bytes.byteLength),e.writeBytes(t.texture.bytes))}var ia=0x4f454341,aa=1,oa=2,sa=3,ca=4,la=5,ua=6,da=7;function fa(e){switch(e.kind){case`line`:return 37;case`circle`:return 30;case`arc`:return 46;case`ellipse`:return 71;case`point`:return 21;case`path`:return 10+e.vertices.length*8;case`spline`:return 10+(e.controlPoints.length+e.knots.length+e.weights.length+(e.fitPoints?.length??0))*8+16;default:return e}}function pa(e,t){if(e.length===0)return[];let n=[],r=[],i=64,a=()=>{r.length!==0&&(n.push(r),r=[],i=64)};for(let n of e){let e=fa(n);r.length>0&&i+e>t&&a(),r.push(n),i+=e}return a(),n}function ma(e){let t=new oi;t.writeU32(ia),t.writeU8(1),t.writeU8(0),t.writeU8(0),t.writeU8(0);let n=[],r=new Map,i=e=>{let t=r.get(e);if(t!=null)return t;let i=n.length;return n.push(e),r.set(e,i),i};for(let t of e.primitives)i(t.layer);t.writeU32(n.length);for(let e of n)t.writeString(e);t.writeU32(e.primitives.length);for(let n of e.primitives)eo(t,n,i(n.layer));return t.toUint8Array()}async function ha(e){let t=ma(e);return{uncompressed:t,compressed:(await li(t)).bytes}}function ga(e,t){e.writeU8(t<0?0:1)}function _a(e,t){e.writeU32(t.length);for(let n of t)e.writeF64(n)}function eo(e,t,n){switch(t.kind){case`line`:e.writeU8(aa),e.writeU32(n),e.writeF64(t.x0),e.writeF64(t.y0),e.writeF64(t.x1),e.writeF64(t.y1);return;case`circle`:e.writeU8(oa),e.writeU32(n),e.writeF64(t.cx),e.writeF64(t.cy),e.writeF64(t.r),ga(e,t.normalSign);return;case`arc`:e.writeU8(sa),e.writeU32(n),e.writeF64(t.cx),e.writeF64(t.cy),e.writeF64(t.r),e.writeF64(t.startAngle),e.writeF64(t.endAngle),ga(e,t.normalSign);return;case`ellipse`:e.writeU8(ca),e.writeU32(n),e.writeF64(t.cx),e.writeF64(t.cy),e.writeF64(t.majorX),e.writeF64(t.majorY),e.writeF64(t.majorR),e.writeF64(t.minorR),e.writeF64(t.startAngle),e.writeF64(t.endAngle),e.writeU8(+!!t.closed),ga(e,t.normalSign??1);return;case`spline`:e.writeU8(la),e.writeU32(n),_a(e,t.controlPoints),e.writeU32(t.degree),_a(e,t.knots),_a(e,t.weights),e.writeU8(+!!t.closed),_a(e,t.fitPoints??[]);return;case`point`:e.writeU8(ua),e.writeU32(n),e.writeF64(t.x),e.writeF64(t.y);return;case`path`:e.writeU8(da),e.writeU32(n),e.writeU8(+!!t.closed),_a(e,t.vertices);return;default:throw Error(`Unsupported osnap primitive: ${String(t)}`)}}var to=0x58454341;function no(e){if(e.version!==4)throw Error(`Unsupported snapshot version: ${e.version}`);let t=new oi;t.writeU32(to),t.writeU8(4),t.writeU8(0),t.writeU8(0),t.writeU8(0),t.writeJson(ro(e)),t.writeJson(e.layers),t.writeString(e.activeLayoutBtrId),t.writeU32(e.layouts.length);for(let n of e.layouts)io(t,n);return t.toUint8Array()}function ro(e){let t={...e.meta.savedViews??{}},n={...e.meta.fitExtents??{}};for(let r of e.layouts)r.savedView&&(t[r.btrId]=r.savedView),r.fitExtents&&(n[r.btrId]=r.fitExtents);let r=Object.keys(t).length>0,i=Object.keys(n).length>0;if(!r&&!i){if(e.meta.savedViews==null&&e.meta.fitExtents==null)return e.meta;let{savedViews:t,fitExtents:n,...r}=e.meta;return r}let{savedViews:a,fitExtents:o,...s}=e.meta;return{...s,...r?{savedViews:t}:{},...i?{fitExtents:n}:{}}}function io(e,t){e.writeString(t.btrId),e.writeString(t.name),e.writeU8(+!!t.isModelSpace),ao(e,t.osnap),e.writeJson(t.viewports??null),e.writeU32(t.lineBatches.length);for(let n of t.lineBatches)na(e,n);e.writeU32(t.meshBatches.length);for(let n of t.meshBatches)ra(e,n)}function ao(e,t){if(!t||t.primitives.length===0){e.writeU32(0);return}let n=ma(t);e.writeU32(n.length),e.writeBytes(n)}var oo=`application/vnd.mlightcad.acex-snapshot+binary`;function so(e){if(e.version!==4)throw Error(`Unsupported snapshot version: ${e.version}`);let t=ci(no(e));return{payload:fi(t.bytes,`base85`),compression:t.compression}}function q(e,t,n){if(n<=0)return new Float32Array;if(e instanceof Float32Array)return e.subarray(t,t+n).slice();let r=new Float32Array(n);for(let i=0;i<n;i++)r[i]=e[t+i];return r}function co(e,t,n){if(n<=0)return new Uint32Array;let r=new Uint32Array(n);for(let i=0;i<n;i++)r[i]=e[t+i];return r}function lo(e,t){if(t.length===0)return{positions:e,indices:t};let n=0;for(let e=0;e<t.length;e++){let r=t[e];r>n&&(n=r)}let r=(n+1)*3;return r>=e.length?{positions:e,indices:t}:{positions:q(e,0,r),indices:t}}function uo(e,t){return e+t}var fo={x:0,y:0,z:0};function po(e,t){let n=t.elements,r=e.positions;if(r.length===0)return{positions:new Float32Array,indices:e.indices};let i=new Float32Array(r.length);for(let e=0;e<r.length;e+=3){let t=r[e],a=r[e+1],o=r[e+2];i[e]=n[0]*t+n[4]*a+n[8]*o+n[12],i[e+1]=n[1]*t+n[5]*a+n[9]*o+n[13],i[e+2]=n[2]*t+n[6]*a+n[10]*o+n[14]}return{positions:i,indices:e.indices?new Uint32Array(e.indices):void 0}}function mo(e,t){let n=t*3;return Number.isFinite(e[n])&&Number.isFinite(e[n+1])&&Number.isFinite(e[n+2])}function ho(e,t){let n=e.positions,r=n.length/3|0;if(r===0||t<=0)return e;let i=!1;for(let e=0;e<n.length;e++)if(!Number.isFinite(n[e])){i=!0;break}if(!i)return e;let a=e.indices;if(a&&a.length>0){let e=[];for(let i=0;i+t<=a.length;i+=t){let o=!0;for(let e=0;e<t;e++){let t=a[i+e];if(t<0||t>=r||!mo(n,t)){o=!1;break}}if(o)for(let n=0;n<t;n++)e.push(a[i+n])}if(e.length===0)return{positions:new Float32Array};let i=new Int32Array(r);i.fill(-1);let o=[],s=new Uint32Array(e.length);for(let t=0;t<e.length;t++){let r=e[t],a=i[r];if(a<0){a=o.length/3,i[r]=a;let e=r*3;o.push(n[e],n[e+1],n[e+2])}s[t]=a}return{positions:Float32Array.from(o),indices:s}}let o=[];for(let e=0;e+t<=r;e+=t){let r=!0;for(let i=0;i<t;i++)if(!mo(n,e+i)){r=!1;break}if(r)for(let r=0;r<t;r++){let t=(e+r)*3;o.push(n[t],n[t+1],n[t+2])}}return o.length===0?{positions:new Float32Array}:{positions:Float32Array.from(o)}}function go(e){let t=e.positions;if(t.length<3)return{slice:e,offset:[0,0,0]};let n=1/0,r=1/0,i=1/0,a=-1/0,o=-1/0,s=-1/0,c=0;for(let e=0;e<t.length;e+=3){let l=t[e],u=t[e+1],d=t[e+2];Number.isFinite(l)&&Number.isFinite(u)&&Number.isFinite(d)&&(c++,n=Math.min(n,l),r=Math.min(r,u),i=Math.min(i,d),a=Math.max(a,l),o=Math.max(o,u),s=Math.max(s,d))}if(c===0)return{slice:{positions:new Float32Array},offset:[0,0,0]};let l=[(n+a)/2,(r+o)/2,(i+s)/2],u=new Float32Array(t.length);for(let e=0;e<t.length;e+=3){let n=t[e],r=t[e+1],i=t[e+2];!Number.isFinite(n)||!Number.isFinite(r)||!Number.isFinite(i)?(u[e]=0,u[e+1]=0,u[e+2]=0):(u[e]=n-l[0],u[e+1]=r-l[1],u[e+2]=i-l[2])}return{slice:{positions:u,indices:e.indices?new Uint32Array(e.indices):void 0},offset:l}}function _o(e,t,n={}){return e.updateMatrixWorld(!0),go(po(t,e.matrixWorld))}function es(e){let t=e.image;if(!t||typeof document>`u`)return;let n=document.createElement(`canvas`),r=n.getContext(`2d`);if(!r)return;try{if(t instanceof ImageData)n.width=t.width,n.height=t.height,r.putImageData(t,0,0);else if(ns(t)){n.width=t.width,n.height=t.height;let e=is(t.data,t.width*t.height),i=new ImageData(new Uint8ClampedArray(e),t.width,t.height);r.putImageData(i,0,0)}else if(ts(t)){let e=rs(t);if(!e)return;n.width=e.width,n.height=e.height,r.drawImage(t,0,0)}else return}catch{return}let i=n.toDataURL(`image/png`),a=i.indexOf(`,`);if(a<0)return;let o=atob(i.slice(a+1)),s=new Uint8Array(o.length);for(let e=0;e<o.length;e++)s[e]=o.charCodeAt(e);return{mimeType:`image/png`,bytes:s}}function ts(e){return e instanceof HTMLImageElement||e instanceof HTMLCanvasElement||typeof OffscreenCanvas<`u`&&e instanceof OffscreenCanvas||typeof ImageBitmap<`u`&&e instanceof ImageBitmap||typeof HTMLVideoElement<`u`&&e instanceof HTMLVideoElement}function ns(e){if(!e||typeof e!=`object`)return!1;let t=e;return t.data!=null&&typeof t.width==`number`&&typeof t.height==`number`&&t.width>=1&&t.height>=1}function rs(e){let t=Number(e.width),n=Number(e.height);if(e instanceof HTMLImageElement?(t=e.naturalWidth||e.width,n=e.naturalHeight||e.height):typeof HTMLVideoElement<`u`&&e instanceof HTMLVideoElement&&(t=e.videoWidth||e.width,n=e.videoHeight||e.height),!(!Number.isFinite(t)||!Number.isFinite(n)||t<1||n<1))return{width:t,height:n}}function is(e,t){let n=t*4;if(e instanceof Uint8ClampedArray&&e.length>=n)return e.length===n?e:e.subarray(0,n);let r=new Uint8ClampedArray(n),i=Math.min(n,e.length);for(let t=0;t<i;t++)r[t]=e[t];if(e.length>=t*3&&e.length<n)for(let n=t-1;n>=0;n--){let t=n*3,i=n*4;r[i]=e[t],r[i+1]=e[t+1],r[i+2]=e[t+2],r[i+3]=255}return r}function as(e,t){let n=e.getAttribute(`uv`);if(!n||n.count===0||n.itemSize<2)return;let r=Math.floor(t.length/3)*2;if(r<=0)return;let i=n.array;if(!(n.count*n.itemSize<r))return q(i,0,r)}function os(e){let t=e;return!t.map&&t.transparent===!0&&typeof t.opacity==`number`&&t.opacity<.01}function ss(e){let t=e;if(t.isShaderMaterial===!0||e.type===`ShaderMaterial`)return t}function cs(e){let t=ss(e);if(!t)return;let n=t.uniforms.pattern,r=t.uniforms.patternLength;if(!n||!r)return;let i=n.value;if(Array.isArray(i)&&i.length!==0)return{pattern:[...i],patternLength:Number(r.value),viewportScale:Number(t.uniforms.u_viewportScale?.value??1)}}function ls(e){let t=ss(e);if(!t)return;let n=t.uniforms.u_patternLines;if(!n)return;let r=n.value;if(Array.isArray(r)&&r.length!==0)return{patternAngle:Number(t.uniforms.u_patternAngle?.value??0),patternLines:r.map(ds)}}function us(e){let t=ss(e);if(!t||t.uniforms.u_patternLines)return;let n=t.uniforms.u_startColor?.value,r=t.uniforms.u_endColor?.value,i=t.uniforms.u_gradientType;if(n!=null&&n.getHex&&i!=null)return{startColor:n.getHex(),endColor:(r?.getHex)?.call(r)??n.getHex(),angle:Number(t.uniforms.u_angle?.value??0),shift:Number(t.uniforms.u_shift?.value??0),gradientType:Number(i.value)}}function ds(e){return{angle:e.angle,base:[e.base.x,e.base.y],offset:[e.offset.x,e.offset.y],dashLengths:[...e.dashLengths],patternLength:e.patternLength}}function fs(e){let t=e.length/3;if(t<2)return new Float32Array;let n=new Float32Array(t);for(let r=0;r<t;r+=2){r===0?n[r]=0:n[r]=n[r-1];let t=e[r*3],i=e[r*3+1],a=e[r*3+2]??0,o=e[(r+1)*3],s=e[(r+1)*3+1],c=e[(r+1)*3+2]??0,l=o-t,u=s-i,d=c-a;n[r+1]=n[r]+Math.sqrt(l*l+u*u+d*d)}return n}function ps(e,t){let n=e.getAttribute(t);if(!n||n.count===0)return;let r=n.itemSize;if(e.getIndex())return q(n.array,0,n.count*r);let i=e.drawRange,a=n.count,o=Math.max(0,Math.min(Math.floor(i.start),a)),s=Math.max(0,a-o),c=!Number.isFinite(i.count)||i.count<=0?s:Math.min(Math.floor(i.count),s);if(!(c<=0))return q(n.array,o*r,c*r)}function ms(e,t){let n=t[0],r=t[1],i=t[4],a=t[5],o=t[12],s=t[13],c=Math.atan2(r,n),l=(e,t)=>[n*e+i*t+o,r*e+a*t+s],u=(e,t)=>[n*e+i*t,r*e+a*t],d=(e,t,n)=>{let r=Math.cos(n),i=Math.sin(n);return[r*e-i*t,i*e+r*t]};return{patternAngle:e.patternAngle,patternLines:e.patternLines.map(t=>{let n=t.angle+e.patternAngle,r=t.angle+c,i=r+e.patternAngle,[a,o]=u(Math.cos(n),Math.sin(n)),s=Math.hypot(a,o),[f,p]=d(t.offset[0],t.offset[1],n),[m,h]=u(f,p),g=d(m,h,-i);return{angle:r,base:l(t.base[0],t.base[1]),offset:g,dashLengths:t.dashLengths.map(e=>e*s),patternLength:t.patternLength*s}})}}function hs(e,t){return{patternAngle:e.patternAngle,patternLines:e.patternLines.map(n=>{let r=new ge(n.base[0]-t[0],n.base[1]-t[1]),i=new ge(n.offset[0],n.offset[1]);return A(r,i,n.angle,e.patternAngle,n.patternLength),{angle:n.angle,base:[r.x,r.y],offset:[n.offset[0],n.offset[1]],dashLengths:[...n.dashLengths],patternLength:n.patternLength}})}}function gs(e,t){return!Number.isFinite(e)||e<0?0:Math.min(Math.floor(e),t)}function _s(e,t,n){let r=Math.max(0,t-n);return!Number.isFinite(e)||e<=0?r:Math.min(Math.floor(e),r)}function ec(e){let t=e.getAttribute(`position`);if(!t)return{positions:new Float32Array};let n=e.drawRange,r=t.array,i=t.itemSize,a=e.getIndex();if(a){let e=q(r,0,t.count*i),o=a.array,s=gs(n.start,a.count);return lo(e,co(o,s,_s(n.count,a.count,s)))}let o=gs(n.start,t.count),s=_s(n.count,t.count,o);return{positions:q(r,o*i,s*i)}}function tc(e){return r(e.flags)&&ne(e.flags)}function nc(e){let{count:t}=e.mappingStats;for(let n=0;n<t;n++){let t;try{t=e.getGeometryRangeAt(n)}catch{continue}if(tc(t)&&t.bboxIntersectionCheck)return!0}return!1}function rc(e){return O(e).bboxIntersectionCheck===!0}function ic(e,t){let n=t.getAttribute(`position`);if(!n)return{positions:new Float32Array};let r=n.itemSize,i=n.array,a=t.getIndex(),{count:o}=e.mappingStats;if(a){let t=q(i,0,n.count*r),s=a.array,c=0,l=[];for(let t=0;t<o;t++){let n;try{n=e.getGeometryRangeAt(t)}catch{continue}let r=n.indexStart??0,i=n.indexCount??0;!tc(n)||i<=0||(l.push({start:r,count:i}),c+=i)}if(c===0)return{positions:new Float32Array};let u=new Uint32Array(c),d=0;for(let e of l)for(let t=0;t<e.count;t++)u[d++]=s[e.start+t];return lo(t,u)}let s=0,c=[];for(let t=0;t<o;t++){let n;try{n=e.getGeometryRangeAt(t)}catch{continue}if(!tc(n)||n.vertexCount<=0)continue;let i=n.vertexCount*r;c.push({start:n.vertexStart*r,floatCount:i}),s+=i}if(s===0)return{positions:new Float32Array};let l=new Float32Array(s),u=0;if(i instanceof Float32Array)for(let e of c)l.set(i.subarray(e.start,e.start+e.floatCount),u),u+=e.floatCount;else for(let e of c)for(let t=0;t<e.floatCount;t++)l[u++]=i[e.start+t];return{positions:l}}function ac(e,t,n){e.push(t.getX(n),t.getY(n),t.getZ(n))}function oc(e,t){let n=t.getAttribute(`instanceStart`),r=t.getAttribute(`instanceEnd`);if(!n||!r)return{positions:new Float32Array};let{count:i}=e.mappingStats,a=[];for(let t=0;t<i;t++){let i;try{i=e.getGeometryRangeAt(t)}catch{continue}if(!tc(i)||i.vertexCount<=0)continue;let o=i.vertexStart,s=o+i.vertexCount;for(let e=o;e<s;e++)ac(a,n,e),ac(a,r,e)}return{positions:new Float32Array(a)}}function sc(e,t){let n=e.instanceCount;if(Number.isFinite(n)&&n>=0)return Math.min(Math.floor(n),t);let r=e.drawRange,i=gs(r.start,t);return _s(r.count,t,i)}function cc(e){let t=e.getAttribute(`instanceStart`),n=e.getAttribute(`instanceEnd`);if(!t||!n||t.count===0)return{positions:new Float32Array};let r=sc(e,t.count);if(r<=0)return{positions:new Float32Array};let i=[];for(let e=0;e<r;e++){let r=[t.getX(e),t.getY(e),t.getZ(e)],a=[n.getX(e),n.getY(e),n.getZ(e)];!r.every(Number.isFinite)||!a.every(Number.isFinite)||i.push(r[0],r[1],r[2],a[0],a[1],a[2])}return{positions:new Float32Array(i)}}function lc(e,t){let n=e;for(;n&&n!==t;){if(n.visible===!1)return!1;n=n.parent}return!0}function uc(e){if(e instanceof ae)return e.linewidth}function dc(e){if(`material`in e){let t=e.userData.originalMaterial??e.material;return Array.isArray(t)?t[0]:t}return e.material}function fc(e){let t=ft(e),n=t.layer??`0`,r=e,i=r.color==null?t.color??0xffffff:r.color.getHex(),a=cs(e),o=ls(e),s=us(e);if(e instanceof tt||e.type===`ShaderMaterial`){let t=e.uniforms.u_color?.value;t!=null&&t.getHex?i=t.getHex():s&&(i=s.startColor)}return{color:i,layer:n,linePattern:a,hatchPattern:o,gradientFill:s,side:o||s?e.side:void 0}}function pc(e,t,n){let r=function(e,t){let n=ft(t).drawOrder??e.renderOrder;return n===0?void 0:n}(t,n);r!=null&&(e.renderOrder=r)}function mc(e,t){if(!t)return;let n=e.userData.bakedWorldMatrix;return n&&n.length>=16?ms(t,n):(e.updateMatrixWorld(!0),ms(t,Array.from(e.matrixWorld.elements)))}function hc(e){return function(e){e.updateMatrixWorld(!0);let t=e.matrixWorld.elements;return fo.x=t[12],fo.y=t[13],fo.z=t[14],[fo.x,fo.y,fo.z]}(e)}function gc(e,t,n={}){let r=_o(e,t,n);return{...r.slice,offset:r.offset}}function _c(e){if(e.indices&&e.indices.length>=3)return e;let t=e.positions.length/3|0;if(t<3||t%3!=0)return e;let n=new Uint32Array(t);for(let e=0;e<t;e++)n[e]=e;return{...e,indices:n}}function el(e,t,n,r,i,a=!1){a&&(r=_c(r));let o=fc(t),s=mc(n,o.hatchPattern),c=s?hs(s,i):void 0,l=o.gradientFill?ps(e,`gradientPosition`):void 0,u={layer:o.layer,color:o.color,offset:i,hatchPattern:c,gradientFill:o.gradientFill,gradientPositions:l,side:o.side,...r},d=t;if(d.map){let t=es(d.map),n=as(e,r.positions);if(!t||!n)return;u.texture=t,u.uvs=n,u.color=0xffffff,u.side=2}return pc(u,n,t),u}function tl(e){let t=oc(e,e.geometry);if(t.positions.length===0)return;let{color:n,layer:r}=fc(e.material),i=uc(e.material),a={layer:r,color:n,offset:hc(e),lineWidth:i,...t};return nc(e)&&(a.excludeFromOsnap=!0),pc(a,e,e.material),a}function nl(e){let t=ic(e,e.geometry);if(t.positions.length===0)return;let{color:n,layer:r,linePattern:i}=fc(e.material),a=i?fs(t.positions):void 0,o={layer:r,color:n,offset:hc(e),linePattern:i,lineDistances:a,...t};return nc(e)&&(o.excludeFromOsnap=!0),pc(o,e,e.material),o}function rl(e){let t=ic(e,e.geometry);if(t.positions.length===0)return;let n=el(e.geometry,e.material,e,t,hc(e));if(n)return{points:!0,...n}}var J=new ut,il=new ut,al=new ce;al.matrixAutoUpdate=!1;function ol(e){let t=e.elements;for(let e=0;e<16;e++)if(!Number.isFinite(t[e]))return!1;let n=Math.hypot(t[0],t[1],t[2]),r=Math.hypot(t[4],t[5],t[6]),i=Math.hypot(t[8],t[9],t[10]);return n+r+i>=1e-8}function sl(e,t){let n=ho(ec(e.geometry),t),r=n.positions.length;if(r===0)return;e.updateMatrixWorld(!0);let i=e.instanceMatrix.array,a=n.indices?.length??0,o=0;for(let t=0;t<e.count;t++)J.fromArray(i,t*16),ol(J)&&o++;if(o===0)return;let s=new Float32Array(o*r),c=n.indices==null?void 0:new Uint32Array(o*a),l=r/3,u=0;for(let t=0;t<e.count;t++){if(J.fromArray(i,t*16),!ol(J))continue;il.multiplyMatrices(e.matrixWorld,J);let o=po(n,il);if(s.set(o.positions,u*r),c&&o.indices){let e=u*l;for(let t=0;t<o.indices.length;t++)c[u*a+t]=o.indices[t]+e}u++}let d=go(ho({positions:s,indices:c},t));if(d.slice.positions.length!==0)return{slice:d.slice,offset:d.offset}}function cl(e,t){e.updateMatrixWorld(!0);let n=e.instanceMatrix.array;for(let r=0;r<e.count;r++)J.fromArray(n,r*16),ol(J)&&(il.multiplyMatrices(e.matrixWorld,J),t(il))}function ll(e,t){let n=sl(e,2);if(!n)return;let r=dc(e),{color:i,layer:a,linePattern:o}=fc(r),s=o?fs(n.slice.positions):void 0,c={layer:a,color:i,offset:n.offset,linePattern:o,lineDistances:s,...n.slice};rc(e)&&(c.excludeFromOsnap=!0),pc(c,e,r),t.push(c)}function ul(e,t,n){let r=dc(e);if(!n&&os(r))return;if(!n&&function(e){let t=fc(e),n=e;return!!(t.hatchPattern||t.gradientFill||n.map)}(r)){let n=ho(ec(e.geometry),3);if(n.positions.length===0)return;cl(e,i=>{let a=ho(po(n,i),3);if(a.positions.length===0)return;let o=go(a);al.matrix.copy(i),al.matrixWorld.copy(i),al.matrixWorldNeedsUpdate=!1;let s=el(e.geometry,r,al,o.slice,o.offset,!0);s&&t.push(s)});return}let i=sl(e,n?1:3);if(!i)return;let a=el(e.geometry,r,e,i.slice,i.offset,!n);a&&t.push(n?{...a,points:!0}:a)}function dl(e){let t=e;return e instanceof ot||t.isLineSegments2===!0||e.type===`LineSegments2`}function fl(e){let t=e;return e instanceof me||t.isLineSegments===!0||e.type===`LineSegments`}function pl(e){let t=e;return e instanceof oe||t.isMesh===!0||t.isInstancedMesh===!0||e.type===`Mesh`}function ml(e){let t=[],n=[];return e.traverse(r=>{if(!(nt(r)||D(r)||!(r.renderOrder<1e4||r.isInstancedMesh===!0)&&O(r).sharesTemplateGeometry===!0)){if(function(e){let t=e;return t.isInstancedMesh===!0&&t.instanceMatrix!=null&&typeof t.count==`number`&&t.geometry!=null}(r)){if(!lc(r,e))return;r.isPoints===!0?ul(r,n,!0):fl(r)&&!dl(r)?ll(r,t):pl(r)&&!dl(r)&&ul(r,n,!1);return}if(r instanceof te){let e=nl(r);e&&t.push(e);return}if(r instanceof _){let e=tl(r);e&&t.push(e);return}if(r instanceof u){let e=function(e){let t=ic(e,e.geometry);if(t.positions.length!==0)return el(e.geometry,e.material,e,t,hc(e),!0)}(r);e&&n.push(e);return}if(r instanceof l){let e=rl(r);e&&n.push(e);return}if(dl(r)){if(!lc(r,e))return;let n=cc(r.geometry);if(n.positions.length===0)return;let i=dc(r),{color:a,layer:o}=fc(i),{offset:s,...c}=gc(r,n),l={layer:o,color:a,offset:s,lineWidth:uc(i),...c};rc(r)&&(l.excludeFromOsnap=!0),pc(l,r,i),t.push(l)}else if(fl(r)&&!(r instanceof te)){if(!lc(r,e))return;let n=ho(ec(r.geometry),2);if(n.positions.length===0)return;let i=dc(r),{color:a,layer:o,linePattern:s}=fc(i),{offset:c,...l}=gc(r,n),u={layer:o,color:a,offset:c,linePattern:s,lineDistances:s?fs(l.positions):void 0,...l};rc(r)&&(u.excludeFromOsnap=!0),pc(u,r,i),t.push(u)}else if(pl(r)&&!dl(r)&&!(r instanceof u)){if(!lc(r,e))return;let t=dc(r);if(os(t))return;let i=ho(ec(r.geometry),3);if(i.positions.length===0)return;let{offset:a,...o}=gc(r,i),s=el(r.geometry,t,r,o,a,!0);s&&n.push(s)}}}),{lineBatches:t,meshBatches:n}}var hl={size:8,colorCss:`#0080ff`,hotColorCss:`#ff0000`};function gl(e){let t=new he(le.ByACI,e);return t.cssColor??`rgb(${t.red}, ${t.green}, ${t.blue})`}function _l(e){try{let t=ue.instance(),n=t.getVar(S.GRIPSIZE,e),r=t.getVar(S.GRIPCOLOR,e),i=t.getVar(S.GRIPHOT,e);return!(n>0)||!Number.isFinite(n)?hl:{size:n,colorCss:gl(r),hotColorCss:gl(i)}}catch{return hl}}function eu(e,t){let n=e.extmin,r=e.extmax,i=_l(e);return{title:t?.title,extents:{minX:n.x,minY:n.y,maxX:r.x,maxY:r.y},units:{insunits:e.insunits,lunits:e.lunits,luprec:e.luprec,aunits:e.aunits,auprec:e.auprec,measurement:e.measurement,ltscale:e.ltscale,angbase:e.angbase,angdir:e.angdir},grip:i,background:t?.background??0}}function tu(e,t,n,r,i){return Math.atan2(r-t,i*(n-e))}function nu(e){return e.z>=0?1:-1}function ru(e,t,n){if(!(n.radius>0)||!Number.isFinite(n.radius))return;let r=n.clockwise?-1:1,i=n.center.x,a=n.center.y;e.push({kind:`arc`,layer:t,cx:i,cy:a,r:n.radius,startAngle:tu(i,a,n.startPoint.x,n.startPoint.y,r),endAngle:tu(i,a,n.endPoint.x,n.endPoint.y,r),normalSign:r})}function Y(e,t){let n=new z(t.x,t.y,t.z??0).applyMatrix4(e);return{x:n.x,y:n.y}}function iu(e){let t=e.elements;return new ut(t[0],t[4],t[8],t[12],t[1],t[5],t[9],t[13],t[2],t[6],t[10],t[14],t[3],t[7],t[11],t[15])}function au(e,t){return new ut().multiplyMatrices(e,iu(t))}function ou(e,t){let n=new z(t.x,t.y,t.z??0).transformDirection(e).normalize();return{x:n.x,y:n.y}}function su(e){let t=new z(e.elements[0],e.elements[1],e.elements[2]).length(),n=new z(e.elements[4],e.elements[5],e.elements[6]).length();return et.equal(t,n,at*Math.max(t,n,1))}function cu(e,t){let n=e.tables.blockTable.getIdAt(t);if(n)return n;for(let n of e.tables.blockTable.newIterator())if(n.objectId===t)return n;let r=e.tables.blockTable.modelSpace;if(r.objectId===t)return r}function lu(e){if(e instanceof ct)return!0;let t=e;return(t.type===`LINE`||t.type===`Line`)&&t.startPoint!=null&&t.endPoint!=null}function uu(e,t){return e.blockTableRecord??(e.blockName?t.tables.blockTable.getAt(e.blockName):void 0)}function du(e,t){let n=uu(e,t);if(n)return n;let r=e.owningBlockRecordId;return r?t.tables.blockTable.getAt(r):void 0}function fu(e){return e.getFullInsertionTransform()}function X(e,t,n,r,i){if(r.length<2)return;let a=su(n),o=n.elements[0]*n.elements[5]-n.elements[4]*n.elements[1]<0?-1:1,s=[];for(let e of r){let t=Y(n,e),r=e.bulge??0;et.isPositive(Math.abs(r))&&(r=a?r*o:0),s.push(t.x,t.y,r)}e.push({kind:`path`,layer:t,closed:i,vertices:s})}function pu(e,t){return et.equal(e.x,t.x)&&et.equal(e.y,t.y)}function mu(e){return(e.clockwise?-1:1)*Math.tan(e.deltaAngle/4)}function hu(e,t,n,r){if(e.length===0){e.push({x:t.x,y:t.y,z:t.z??0,bulge:r}),e.push({x:n.x,y:n.y,z:n.z??0,bulge:0});return}let i=e[e.length-1];pu(i,t)?i.bulge=r:(i.bulge=0,e.push({x:t.x,y:t.y,z:t.z??0,bulge:r})),e.push({x:n.x,y:n.y,z:n.z??0,bulge:0})}function gu(e){return e.length>=2&&pu(e[0],e[e.length-1])&&e.pop(),e}function _u(e,t,n,r,i){if(r.length<2)return;let a=i?r.length:r.length-1;for(let e=0;e<a;e++)r[e],r[(e+1)%r.length]}function ed(e,t,n,r){let i=[r.startPosition];for(let e of r.segments)i.push(e.position);_u(e,t,n,i,r.closed)}function td(e,t,n){if(n.vertices.length>=2)return n.vertices;if(n.vertices.length===0)return[];let r=n.vertices[0],i=t.lastLeaderLinePoint??t.landingPoint??e.landingPoint??e.contentBasePosition;if(!i)return n.vertices;let a=r.x-i.x,o=r.y-i.y,s=(r.z??0)-(i.z??0);return Math.hypot(a,o,s)<=1e-6?n.vertices:[r,i]}function nd(e,t,n,r){for(let i of r.leaders)for(let a of i.leaderLines)_u(e,t,n,td(r,i,a),!1);let i=r=>{if(!r)return;let i=Y(n,r);e.push({kind:`point`,layer:t,x:i.x,y:i.y})};i(r.contentBasePosition),i(r.mtextContent?.anchorPoint),i(r.blockContent?.position)}function rd(e,t,n,r){let i=r.numberOfVertices;if(i<2)return;let a=r.elevation,o=r.closed?i:i-1;for(let s=0;s<o;s++){let o=r.getPointAt(s),c=r.getPointAt((s+1)%i),l=r.getBulgeAt(s),u={x:o.x,y:o.y,z:a},d={x:c.x,y:c.y,z:a};if(et.isPositive(Math.abs(l))){let r=Y(n,u),i=Y(n,d);ru(e,t,new T(r,i,l))}}}function id(e,t,n,r,i,a){let o=Y(n,r),s=new z(n.elements[0],n.elements[1],n.elements[2]).length(),c={kind:`circle`,layer:t,cx:o.x,cy:o.y,r:i*s,normalSign:nu(a)};e.push(c)}function ad(e,t,n,r){let i=Y(n,r.center),a=new z(n.elements[0],n.elements[1],n.elements[2]).length(),o={kind:`arc`,layer:t,cx:i.x,cy:i.y,r:r.radius*a,startAngle:r.startAngle,endAngle:r.endAngle,normalSign:nu(r.normal)};e.push(o)}function od(e,t,n,r){let i=Y(n,r.center),a=ou(n,r._geo?.majorAxis??{x:1,y:0,z:0}),o=Math.hypot(a.x,a.y)||1,s=new z(n.elements[0],n.elements[1],n.elements[2]).length(),c=new z(n.elements[4],n.elements[5],n.elements[6]).length(),l={kind:`ellipse`,layer:t,cx:i.x,cy:i.y,majorX:a.x/o,majorY:a.y/o,majorR:r.majorAxisRadius*s,minorR:r.minorAxisRadius*c,startAngle:r.startAngle,endAngle:r.endAngle,closed:r.closed,normalSign:nu(r.normal)};e.push(l)}function sd(e,t,n,r){var i,a;let o=r._geo;if(!((i=o?.controlPoints)!=null&&i.length))return;let s=[];for(let e of o.controlPoints){let t=Y(n,e);s.push(t.x,t.y)}let c={kind:`spline`,layer:t,controlPoints:s,degree:o.degree??3,knots:[...o.knots??[]],weights:[...o.weights??[]],closed:o.closed??!1};if((a=o.fitPoints)!=null&&a.length){c.fitPoints=[];for(let e of o.fitPoints){let t=Y(n,e);c.fitPoints.push(t.x,t.y)}}e.push(c)}var cd=1e-6;function ld(e){let t=e.elevation,n=e._geo?.vertices;return n&&n.length>1?n.map(e=>({x:e.x,y:e.y,z:t,bulge:e.bulge,startWidth:e.startWidth,endWidth:e.endWidth})):Array.from({length:e.numberOfVertices},(n,r)=>{let i=e.getPoint2dAt(r);return{x:i.x,y:i.y,z:t,bulge:0}})}function ud(e,t,n,r){let i=ld(r),a=i.length;if(a<2)return;if(i.some(e=>{let t=Math.max(0,e.startWidth??0),n=Math.max(0,e.endWidth??0);return t>cd||n>cd})){X(e,t,n,i,r.closed);return}let o=r.closed?a:a-1;for(let r=0;r<o;r++){let o=i[r],s=i[(r+1)%a],c=o.bulge??0;if(et.isPositive(Math.abs(c))){let r=Y(n,o),i=Y(n,s);ru(e,t,new T(r,i,c))}}}function dd(e,t,n,r,i){let a=Y(n,{x:r.center.x,y:r.center.y,z:i}),o=ou(n,{x:Math.cos(r.rotation),y:Math.sin(r.rotation),z:0}),s=Math.hypot(o.x,o.y)||1,c=new z(n.elements[0],n.elements[1],n.elements[2]).length(),l=new z(n.elements[4],n.elements[5],n.elements[6]).length();e.push({kind:`ellipse`,layer:t,cx:a.x,cy:a.y,majorX:o.x/s,majorY:o.y/s,majorR:r.majorAxisRadius*c,minorR:r.minorAxisRadius*l,startAngle:r.startAngle,endAngle:r.endAngle,closed:!1,normalSign:r.clockwise?-1:1})}function fd(e,t,n,r,i){let a=r.numberOfVertices;if(a<2)return;let o=[];for(let e=0;e<a;e++){let t=r.getPointAt(e);o.push({x:t.x,y:t.y,z:i,bulge:r.vertices[e]?.bulge??0})}X(e,t,n,o,r.closed)}function pd(e,t,n,r,i){if(r instanceof F){fd(e,t,n,r,i);return}if(!(r instanceof g))return;let a=[],o=!1,s=()=>{let r=gu(a);r.length>=2&&X(e,t,n,r,!1),a.length=0};for(let c of r.curves)c instanceof h?hu(a,{x:c.startPoint.x,y:c.startPoint.y,z:i},{x:c.endPoint.x,y:c.endPoint.y,z:i},0):c instanceof T?hu(a,{x:c.startPoint.x,y:c.startPoint.y,z:i},{x:c.endPoint.x,y:c.endPoint.y,z:i},mu(c)):c instanceof N&&(o=!0,s(),dd(e,t,n,c,i));let c=gu(a);c.length>=2&&X(e,t,n,c,!o)}function md(e,t,n,r){let i=r._geo?.loops;if(!(i!=null&&i.length))return;let a=r.elevation;for(let r of i)pd(e,t,n,r,a)}function hd(e,t,n,r){au(n,fu(r));let i=[0];for(let e=0;e<r.numColumns;e++)i.push(i[e]+r.columnWidth(e));let a=[0];for(let e=0;e<r.numRows;e++)a.push(a[e]-r.rowHeight(e));i[i.length-1],a[a.length-1];for(let e of a);for(let e of i);}function gd(e,t,n,r,i,a,o,s=!0){let c=nf(e.layer,n);if(o&&!o(c))return;let l=du(e,a);if(l&&!i.has(l.objectId)&&function(e){for(let t of e.newIterator())return!0;return!1}(l)){i.add(l.objectId),af(l,au(t,fu(e)),c,r,i,a,o,s),i.delete(l.objectId);return}hd(r,c,t,e);let u=Y(t,e.position);r.push({kind:`point`,layer:c,x:u.x,y:u.y})}function _d(e,t,n,r){let i=r.boundaryPath();if(i.length>1){let e=i[0],t=i[i.length-1];e.x===t.x&&e.y===t.y&&(e.z??0)===(t.z??0)&&(i=i.slice(0,-1))}i.length>=2&&X(e,t,n,i,!0);let a=Y(n,r.position);e.push({kind:`point`,layer:t,x:a.x,y:a.y})}function ef(e,t,n,r){let i=r.position();X(e,t,n,[i.upperLeft,i.upperRight,i.lowerRight,i.lowerLeft],!0);let a=Y(n,r.getLocation());e.push({kind:`point`,layer:t,x:a.x,y:a.y})}function tf(e){let t=e.attributeIterator?.call(e);return t?typeof t.toArray==`function`?t.toArray():[...t]:[]}function nf(e,t){return e===`0`?t:e}function rf(e,t,r,a,o,l,u,f=!0){if(!e.visibility)return;let h=nf(e.layer,r);if(!u||u(h)){if(e instanceof w){gd(e,t,r,a,o,l,u,f);return}if(function(e){return typeof e.getFullInsertionTransform==`function`&&`blockTableRecord`in e}(e)){let n=uu(e,l);if(!n||o.has(n.objectId))return;o.add(n.objectId);let i=e.getFullInsertionTransform(),s=Math.max(1,e.columnCount??1),d=Math.max(1,e.rowCount??1),p=e.columnSpacing??0,m=e.rowSpacing??0,h=nf(e.layer,r);for(let e=0;e<d;e++)for(let r=0;r<s;r++){let s=au(t,i);(r!==0||e!==0)&&s.multiply(new ut().makeTranslation(r*p,e*m,0));let c=Y(s,{x:0,y:0,z:0});a.push({kind:`point`,layer:h,x:c.x,y:c.y}),af(n,s,h,a,o,l,u,f)}for(let n of tf(e))n instanceof c,n.isInvisible||rf(n,t,h,a,o,l,u,f);o.delete(n.objectId);return}if(e instanceof fe){let n=e,r=function(e,t){let n=e.dimBlockId;return n?t.tables.blockTable.getAt(n):void 0}(n,l);if(!r||o.has(r.objectId))return;o.add(r.objectId),af(r,au(t,n.getFullDimBlockTransform()),h,a,o,l,u,!0),o.delete(r.objectId);return}if(lu(e)){(function(e,t,n,r){r.startPoint,r.endPoint})(a,h,t,e);return}if(e instanceof ee){su(t)?id(a,h,t,e.center,e.radius,e.normal):od(a,h,t,function(e){return new y(e.center,e.normal,{x:1,y:0,z:0},e.radius,e.radius,0,ie)}(e));return}if(e instanceof n){su(t)?ad(a,h,t,e):od(a,h,t,function(e){return new y(e.center,e.normal,{x:1,y:0,z:0},e.radius,e.radius,e.startAngle,e.endAngle)}(e));return}if(e instanceof y){od(a,h,t,e);return}if(e instanceof s){sd(a,h,t,e);return}if(e instanceof it){ud(a,h,t,e);return}if(e instanceof I){rd(a,h,t,e);return}if(e instanceof dt){let n=[];for(let t=0;t<e.numberOfVertices;t++)n.push(e.getPointAt(t));_u(a,h,t,n,e.closed);return}if(e instanceof _e){f&&md(a,h,t,e);return}if(e instanceof pt||e instanceof de){e.basePoint,e.unitDir;return}if(e instanceof m){X(a,h,t,[e.getPointAt(0),e.getPointAt(1),e.getPointAt(3),e.getPointAt(2)],!0);return}if(e instanceof b){f&&X(a,h,t,[e.getPointAt(0),e.getPointAt(1),e.getPointAt(3),e.getPointAt(2)],!0);return}if(e instanceof p){let n=e.subGetGripPoints();n.length>=2&&_u(a,h,t,n,n.length>=3);return}if(e instanceof j){let n=e.vertices;n.length>=2&&_u(a,h,t,n,!1);return}if(e instanceof v){ed(a,h,t,e);return}if(e instanceof rt){nd(a,h,t,e);return}if(e instanceof P){let n=Y(t,e.position);a.push({kind:`point`,layer:h,x:n.x,y:n.y});return}if(e instanceof re){let n=Y(t,e.location);a.push({kind:`point`,layer:h,x:n.x,y:n.y});return}if(e instanceof d){f&&ef(a,h,t,e);return}if(e instanceof i){f&&_d(a,h,t,e);return}if(e instanceof k){let n=Y(t,e.position);a.push({kind:`point`,layer:h,x:n.x,y:n.y})}}}function af(e,t,n,r,i,a,o,s=!0){for(let c of e.newIterator())rf(c,t,n,r,i,a,o,s)}function of(e,t,n={}){let r=cu(e,t);if(!r)return{primitives:[]};let i=[];return af(r,new ut,`0`,i,new Set,e,n.includeLayer),{primitives:i.filter(e=>e.kind!==`line`&&sf(e))}}function sf(e){switch(e.kind){case`line`:return Number.isFinite(e.x0)&&Number.isFinite(e.y0)&&Number.isFinite(e.x1)&&Number.isFinite(e.y1);case`circle`:return Number.isFinite(e.cx)&&Number.isFinite(e.cy)&&Number.isFinite(e.r);case`arc`:return Number.isFinite(e.cx)&&Number.isFinite(e.cy)&&Number.isFinite(e.r)&&Number.isFinite(e.startAngle)&&Number.isFinite(e.endAngle);case`ellipse`:return Number.isFinite(e.cx)&&Number.isFinite(e.cy)&&Number.isFinite(e.majorX)&&Number.isFinite(e.majorY)&&Number.isFinite(e.majorR)&&Number.isFinite(e.minorR)&&Number.isFinite(e.startAngle)&&Number.isFinite(e.endAngle);case`spline`:return e.controlPoints.every(e=>Number.isFinite(e))&&e.knots.every(e=>Number.isFinite(e))&&e.weights.every(e=>Number.isFinite(e));case`point`:return Number.isFinite(e.x)&&Number.isFinite(e.y);case`path`:return e.vertices.length>=6&&e.vertices.length%3==0&&e.vertices.every(e=>Number.isFinite(e));default:return e}}var cf=[`en`,`zh`,`cs`,`tr`,`ar`];function lf(e){if(e==null||e===``)return null;let t=e.toLowerCase().replace(`_`,`-`);for(let e of cf)if(t===e||t.startsWith(`${e}-`))return e;return null}var uf=0x43454341;function df(e){if(e.version!==4)throw Error(`Unsupported chunk version: ${e.version}`);let t=new oi;t.writeU32(uf),t.writeU8(4),t.writeU8(0),t.writeU8(0),t.writeU8(0),t.writeString(e.layoutBtrId),t.writeU32(e.lineBatches.length);for(let n of e.lineBatches)na(t,n);t.writeU32(e.meshBatches.length);for(let n of e.meshBatches)ra(t,n);return t.toUint8Array()}async function ff(e){let t=df(e);return{uncompressed:t,compressed:(await li(t)).bytes}}var pf=2097152,mf=2097152,hf=8388608,gf=`drawing.acex.json`;`${gf}`;function _f(...e){return`<svg xmlns="http://www.w3.org/2000/svg" width="1em" height="1em" viewBox="0 0 1024 1024">${e.map(e=>`<path fill="currentColor" d="${e}"/>`).join(``)}</svg>`}var ep=`<path fill="currentColor" d="M9.3333 14.125 5.875 10.6667V14.125H9.3333Zm4.7917-3.4583-3.4583 3.4583H14.125V10.6667ZM10.6667 5.875 14.125 9.3333V5.875H10.6667ZM5.875 9.3333 9.3333 5.875H5.875V9.3333Zm9.2083 5.475c1.2333-1.3 1.9083-3.0333 1.9083-4.825-.0083-3.325-2.35-6.1833-5.6083-6.8417C8.125 2.4833 4.85 4.2 3.55 7.2583c-1.3 3.0583-.275 6.6083 2.4583 8.5 2.725 1.8917 6.4167 1.6 8.8167-.6917.0917-.0833.175-.175.2583-.2583Zm1.2583.5917 2.575 2.575c-.3167.3167-.625.625-.9417.9417-.8583-.8583-1.7167-1.7167-2.575-2.575-3.4083 2.9-8.4917 2.5917-11.525-.6917S.9417 7.275 4.1083 4.1083C7.2667.9417 12.3667.8417 15.65 3.875s3.5917 8.1167.6917 11.525Z"/>`,tp=`<svg xmlns="http://www.w3.org/2000/svg" width="1em" height="1em" viewBox="0 0 20 20">${ep}</svg>`,np=`<svg xmlns="http://www.w3.org/2000/svg" width="1em" height="1em" viewBox="0 0 20 20"><path fill="currentColor" d="M15.0833 14.8083c1.2333-1.3 1.9083-3.0333 1.9083-4.825-.0083-3.325-2.35-6.1833-5.6083-6.8417C8.125 2.4833 4.85 4.2 3.55 7.2583c-1.3 3.0583-.275 6.6083 2.4583 8.5 2.725 1.8917 6.4167 1.6 8.8167-.6917.0917-.0833.175-.175.2583-.2583Zm1.2583.5917 2.575 2.575c-.3167.3167-.625.625-.9417.9417-.8583-.8583-1.7167-1.7167-2.575-2.575-3.4083 2.9-8.4917 2.5917-11.525-.6917C.8417 12.3667.9417 7.275 4.1083 4.1083 7.2667.9417 12.3667.8417 15.65 3.875s3.5917 8.1167.6917 11.525Zm-3.55-2.6083V7.2083H7.2083v5.5833h5.5833ZM5.875 5.875h8.25v8.25H5.875V5.875Z"/></svg>`,rp=`<path fill="currentColor" fill-rule="evenodd" d="M2.25 15h15.5v3.4H2.25Zm1.5 0h.7v1.45h-.7Zm2.95 0h.7v1.45h-.7Zm2.95 0h.7v1.45h-.7Zm2.95 0h.7v1.45h-.7Zm2.95 0h.7v1.45h-.7Z"/>`,Z=`var(--el-color-primary, var(--ml-ui-accent, #409eff))`;function ip(e){return`<svg xmlns="http://www.w3.org/2000/svg" width="1em" height="1em" viewBox="0 0 20 20">${e}${rp}</svg>`}var ap=ip(`<rect fill="${Z}" x="2.9" y="2.5" width="1.25" height="8.8" rx=".2"/><rect fill="${Z}" x="15.85" y="2.5" width="1.25" height="8.8" rx=".2"/><path fill="${Z}" d="M4.4 6.9 7.2 5.05v3.7Z"/><path fill="${Z}" d="M15.6 6.9 12.8 5.05v3.7Z"/><rect fill="${Z}" x="6.7" y="6.25" width="6.6" height="1.3"/>`),op=ip(`<rect fill="${Z}" x="2.9" y="2.5" width="1.25" height="8.8" rx=".2"/><rect fill="${Z}" x="15.85" y="2.5" width="1.25" height="8.8" rx=".2"/><path fill="${Z}" d="M4.4 6.9 7.2 5.05v3.7Z"/><path fill="${Z}" d="M15.6 6.9 12.8 5.05v3.7Z"/><rect fill="${Z}" x="6.7" y="6.25" width="6.6" height="1.3"/><circle fill="currentColor" cx="10" cy="3.45" r="2.2"/><text x="10" y="4.42" text-anchor="middle" font-size="3.15" font-weight="700" font-family="Arial,Helvetica,sans-serif" fill="${Z}">n</text>`),sp=ip(`<g fill="none" stroke="${Z}" stroke-linejoin="miter"><path stroke-width="1.55" stroke-linecap="butt" d="M16.9 12.25H4.9L11.6 3.03"/><path stroke-width="1.7" stroke-linecap="butt" d="M11.05 12.25A6.15 6.15 0 0 0 8.51 7.27"/></g><path fill="${Z}" d="M11.05 12.25 9.85 10.55h2.4Z"/><path fill="${Z}" d="M8.51 7.27 10.46 7.39 9.23 9.09Z"/>`),cp=ip(`<path fill="${Z}" d="M5 12V4.2A7.8 7.8 0 0 1 12.8 12Z"/>`),lp=ip(`<g fill="none" stroke-linejoin="miter"><path stroke="currentColor" stroke-width="1.5" stroke-linecap="butt" d="M4.9 11.6A8.3 8.3 0 0 1 13.2 3.3"/><path stroke="currentColor" stroke-width="1.35" stroke-linecap="square" d="M10.4 11.6H13.2V8.8"/><path stroke="currentColor" stroke-width="1.35" stroke-linecap="butt" d="M13.2 11.6v1.7"/><rect stroke="${Z}" stroke-width="1.15" x="3.65" y="10.35" width="2.5" height="2.5"/><rect stroke="${Z}" stroke-width="1.15" x="11.95" y="2.05" width="2.5" height="2.5"/></g>`),up=ip(`<circle fill="none" stroke="${Z}" stroke-width="1.4" cx="9.1" cy="7.3" r="4.7"/><circle fill="${Z}" cx="9.1" cy="7.3" r="1.05"/><path fill="none" stroke="${Z}" stroke-width="1.35" stroke-linecap="round" d="M9.1 7.3 13.35 3.7"/><path fill="${Z}" d="M13.35 3.7 11.15 4.2 12.55 5.7Z"/>`),dp=ip(`<g fill="none" stroke="${Z}" stroke-linecap="round" stroke-linejoin="round"><path stroke-width="1.4" d="M4 4.8v7.4h7.6"/><path stroke-width="1.2" stroke-dasharray="1.7 1.2" d="M4 6.9h7M11 12.2V6.9"/></g><path fill="${Z}" d="M4 2.5 2.45 4.8h3.1ZM13.8 12.2 11.5 10.7v3Z"/><circle fill="${Z}" cx="11" cy="6.9" r="1.3"/>`),fp=`<svg xmlns="http://www.w3.org/2000/svg" width="1em" height="1em" viewBox="0 0 512 512" fill="currentColor" aria-hidden="true"><path d="M 459.5 0 L 475.5 0 L 476.5 1 L 479.5 1 L 485.5 3 Q 487.8 6.2 492.5 7 L 501 14.5 L 505 19.5 L 511 32.5 Q 510.2 35.8 512 36.5 L 512 52.5 L 511 53.5 L 511 56.5 L 509 62.5 L 506 68.5 L 493 89.5 L 483 108.5 L 478 115.5 L 472 127.5 L 467 134.5 L 457 153.5 L 452 160.5 L 442 179.5 L 437 186.5 L 431 198.5 L 440 213.5 L 440 215.5 L 443 220.5 L 447 232.5 L 448 240.5 L 449 241.5 L 449 245.5 L 450 246.5 L 450 254.5 L 451 255.5 L 451 274.5 L 450 275.5 L 450 283.5 L 449 284.5 L 449 289.5 L 448 290.5 L 448 294.5 L 447 295.5 L 446 302.5 L 442 314.5 L 438 322.5 L 438 324.5 L 428 345.5 L 428 347.5 L 425 352.5 L 422 361.5 L 418 368.5 L 418 370.5 L 415 375.5 L 412 384.5 L 408 391.5 L 408 393.5 L 405 398.5 L 402 407.5 L 398 414.5 L 395 423.5 L 391 430.5 L 391 432.5 L 381 453.5 L 381 455.5 L 378 460.5 L 375 469.5 L 371 476.5 L 368 485.5 L 361.5 497 L 353.5 501 L 348.5 501 L 347.5 500 L 344.5 500 L 329.5 495 L 326.5 493 L 321.5 492 L 318.5 490 L 303.5 485 L 289.5 478 L 287.5 478 L 282 473.5 L 279 467.5 L 279 459.5 L 280 458.5 L 280 455.5 L 281 454.5 L 281 451.5 L 282 450.5 L 283 442.5 L 284 441.5 L 286 431.5 L 285.5 431 L 281.5 435 L 259.5 455 L 255.5 457 L 246.5 457 L 223.5 444 L 189.5 421 L 155.5 394 L 133 373.5 L 130 367.5 L 130 359.5 L 134 352.5 L 223 233.5 L 242 206.5 L 254.5 192 L 271.5 177 L 285.5 168 L 299.5 161 L 314.5 156 L 317.5 156 L 318.5 155 L 330.5 154 L 331.5 153 L 352.5 153 L 354 151.5 L 356 146.5 L 372 120.5 L 374 115.5 L 387 94.5 L 397 75.5 L 402 68.5 L 408 56.5 L 413 49.5 L 423 30.5 L 431 17.5 L 439.5 9 L 449.5 3 L 455.5 1 L 458.5 1 L 459.5 0 Z M 466 30 L 459 33 L 454 39 L 448 51 L 443 58 L 433 77 L 428 84 L 414 110 L 409 117 L 407 122 L 405 124 L 403 129 L 401 131 L 399 136 L 384 161 L 386 162 L 388 162 L 396 166 L 409 175 L 422 153 L 424 148 L 429 141 L 431 136 L 433 134 L 435 129 L 437 127 L 439 122 L 444 115 L 454 96 L 459 89 L 469 70 L 474 63 L 482 47 L 482 43 L 480 38 L 475 32 L 469 30 L 466 30 Z M 333 183 L 332 184 L 328 184 L 327 185 L 324 185 L 323 186 L 320 186 L 314 188 L 300 195 L 286 205 L 271 220 L 267 225 L 266 228 L 410 310 L 412 307 L 412 305 L 416 296 L 418 285 L 419 284 L 419 279 L 420 278 L 420 252 L 419 251 L 419 246 L 417 241 L 417 238 L 411 224 L 402 211 L 389 198 L 371 188 L 362 185 L 352 184 L 351 183 L 333 183 Z M 248 252 L 195 322 L 193 326 L 172 353 L 167 361 L 194 384 L 228 409 L 249 422 L 256 417 L 303 372 L 310 368 L 318 368 L 322 370 L 328 378 Q 327 381 329 382 L 329 386 L 326 395 L 326 399 L 323 408 L 323 411 L 322 412 L 322 416 L 319 425 L 319 428 L 318 429 L 318 432 L 317 433 L 317 437 L 314 446 L 314 449 L 313 450 L 313 453 L 312 454 L 316 456 L 318 456 L 331 462 L 343 466 L 351 448 L 351 446 L 354 441 L 354 439 L 357 434 L 357 432 L 364 418 L 364 416 L 367 411 L 367 409 L 370 404 L 370 402 L 377 388 L 377 386 L 380 381 L 380 379 L 383 374 L 383 372 L 387 365 L 390 356 L 393 351 L 393 349 L 396 344 L 397 339 L 375 326 L 373 324 L 368 322 L 366 320 L 361 318 L 354 313 L 349 311 L 347 309 L 342 307 L 340 305 L 335 303 L 321 294 L 316 292 L 314 290 L 309 288 L 307 286 L 302 284 L 295 279 L 276 269 L 248 252 Z "/><path d="M 170.5 100 L 179.5 100 Q 185 102 188 106.5 L 190 110.5 L 190 134.5 L 184.5 142 L 177.5 145 L 171.5 145 L 166.5 143 L 162 138.5 L 159 129.5 L 159 115.5 L 160 114.5 Q 159.2 109.7 161 107.5 L 166.5 102 L 170.5 100 Z "/><path d="M 131.5 140 L 151.5 140 L 156.5 142 L 162 147.5 L 164 151.5 L 164 159.5 L 163 162.5 L 158.5 168 L 152.5 171 L 130.5 171 L 124.5 168 L 122 165.5 L 119 159.5 L 119 151.5 Q 121.3 145.3 126.5 142 L 131.5 140 Z "/><path d="M 197.5 140 L 218.5 140 L 223.5 142 L 228 146.5 L 231 152.5 L 231 158.5 L 229 163.5 L 223.5 169 L 218.5 171 L 197.5 171 L 192.5 169 L 188 164.5 L 186 160.5 L 185 153.5 L 188 146.5 L 191.5 143 L 197.5 140 Z "/><path d="M 171.5 166 L 177.5 166 L 180.5 167 L 187 171.5 L 190 176.5 L 190 200.5 Q 188 206 183.5 209 L 179.5 211 L 173.5 212 L 167.5 210 L 161 203.5 Q 159.2 201.3 160 196.5 L 159 195.5 L 159 181.5 L 162 172.5 L 165.5 169 L 171.5 166 Z "/><path d="M 50.5 223 L 60.5 223 L 68 228.5 L 71 234.5 L 71 256.5 Q 69.1 262.6 64.5 266 L 59.5 268 L 51.5 268 Q 45.3 265.7 42 260.5 L 40 255.5 L 40 235.5 L 42 230.5 L 48.5 224 L 50.5 223 Z "/><path d="M 13.5 263 L 30.5 263 Q 31.5 265 35.5 264 L 43 270.5 L 45 274.5 L 45 282.5 Q 43.1 288.6 38.5 292 L 33.5 294 L 10.5 294 Q 5 292 2 287.5 L 0 283.5 L 0 274.5 Q 2.3 268.3 7.5 265 L 13.5 263 Z "/><path d="M 80.5 263 L 97.5 263 L 103.5 265 L 108 268.5 L 111 273.5 L 112 279.5 L 109 287.5 L 104.5 292 L 100.5 294 L 77.5 294 Q 71.3 291.7 68 286.5 L 66 281.5 L 66 276.5 L 69 269.5 L 72.5 266 L 80.5 263 Z "/><path d="M 54.5 289 L 61.5 290 L 69 296.5 L 71 301.5 L 71 322.5 L 69 327.5 L 63.5 333 L 58.5 335 L 53.5 335 L 46.5 332 L 43 328.5 L 40 321.5 L 40 302.5 Q 41.8 301.8 41 298.5 L 46.5 292 L 54.5 289 Z "/><path d="M 98.5 400 L 107.5 402 L 113 407.5 L 115 411.5 L 115 434.5 Q 112.7 440.7 107.5 444 L 101.5 446 L 96.5 446 L 90.5 443 L 87 439.5 L 84 430.5 L 84 415.5 L 85 414.5 Q 84.3 410.3 86 408.5 L 92.5 402 L 98.5 400 Z "/><path d="M 55.5 441 L 77.5 441 L 80.5 442 L 86 446.5 L 89 451.5 L 89 460.5 Q 86.7 466.7 81.5 470 L 76.5 472 L 56.5 472 L 51.5 470 L 46 464.5 L 44 460.5 L 44 452.5 L 45 449.5 L 49.5 444 L 55.5 441 Z "/><path d="M 121.5 441 L 144.5 441 Q 150.7 443.3 154 448.5 L 156 453.5 L 156 458.5 L 154 464.5 L 148.5 470 L 146.5 470 L 143.5 472 L 122.5 472 L 116.5 469 L 113 465.5 L 111 461.5 L 110 455.5 Q 112 454.5 111 450.5 L 117.5 443 L 121.5 441 Z "/><path d="M 96.5 467 L 103.5 467 L 106.5 468 L 113 473.5 L 115 478.5 L 115 501.5 Q 113 507 108.5 510 L 104.5 512 L 95.5 512 Q 89.3 509.7 86 504.5 Q 84.3 502.7 85 498.5 L 84 497.5 L 84 482.5 L 87 473.5 L 91.5 469 L 96.5 467 Z "/></svg>`,pp=fp,mp=`<path fill="none" stroke="currentColor" stroke-width="1.35" stroke-linecap="butt" stroke-linejoin="miter" d="M2.6 6.8v8.5h5.2l2.2 2.4 2.2-2.4h5.2"/>`,hp=`<g fill="none" stroke="currentColor" stroke-width="1.2" stroke-linejoin="round" transform="rotate(46 14.8 9)"><rect x="13.65" y="4.7" width="2.3" height="5.6" rx="1.05"/><path d="M13.65 10.3 14.8 12.9 15.95 10.3"/></g>`;function gp(e){return`<svg xmlns="http://www.w3.org/2000/svg" width="1em" height="1em" viewBox="0 0 20 20">${mp}${e}</svg>`}var _p=gp(`<path fill="currentColor" d="M6.4 12.2c-1.85 0-3.3-1.25-3.3-2.85 0-1.35.95-2.5 2.3-2.8.45-1.7 1.95-2.85 3.7-2.85 1.25 0 2.35.55 3.05 1.45.55-.7 1.45-1.15 2.5-1.15 1.85 0 3.25 1.3 3.25 2.95 0 .3-.05.55-.1.8 1.2.4 2.05 1.4 2.05 2.65 0 1.55-1.5 2.8-3.4 2.8H6.4Z"/>`),em=gp(`<rect fill="none" stroke="currentColor" stroke-width="1.35" x="5" y="2.8" width="8.2" height="7.2"/><rect fill="${Z}" x="4.2" y="2" width="2" height="2"/><rect fill="${Z}" x="12.2" y="9" width="2" height="2"/>${hp}`),tm=gp(`<ellipse fill="none" stroke="currentColor" stroke-width="1.35" cx="9" cy="6.6" rx="4" ry="3.6"/><rect fill="${Z}" x="8" y="2.1" width="2" height="2"/><rect fill="${Z}" x="4" y="5.6" width="2" height="2"/>${hp}`),nm=gp(`<path fill="none" stroke="currentColor" stroke-width="1.4" stroke-linecap="round" d="M4.4 12.6 10.2 7"/><rect fill="currentColor" x="10.2" y="1.2" width="7.8" height="5.8" rx=".35"/>`),rm=gp(`<path fill="currentColor" fill-rule="evenodd" d="M10 2.2 15.3 13.1h-2.2l-1.05-2.95H7.95L6.9 13.1H4.7L10 2.2Zm0 3.4-1.15 3.2h2.3L10 5.6Z"/>`),im=gp(`<g transform="rotate(-40 10 7.6)" fill="currentColor"><path d="M3.5 6.75h9V5.15L16.7 7.6 12.5 10.05V8.45h-9Z"/></g>`),am=_f(`M624 475.968V640h144a128 128 0 0 1 128 128H128a128 128 0 0 1 128-128h144V475.968a192 192 0 1 1 224 0M128 896v-64h768v64z`),om=`<svg xmlns="http://www.w3.org/2000/svg" width="1em" height="1em" viewBox="0 0 20 20"><rect x="3.5" y="3" width="13" height="14" rx="1.5" fill="none" stroke="currentColor" stroke-width="1.5"/><path fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" d="M3.5 6.5h13"/><path fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" d="M6.5 9.5h7M6.5 12h7M6.5 14.5h3.2"/><g fill="none" stroke="${Z}" stroke-width="1.7" stroke-linecap="round"><circle cx="14.5" cy="14.7" r="4.2"/><path d="M17.5 17.7 19.5 19.7"/></g></svg>`,sm=om,cm=fp,lm=_f(`M512 160c320 0 512 352 512 352S832 864 512 864 0 512 0 512s192-352 512-352m0 64c-225.28 0-384.128 208.064-436.8 288 52.608 79.872 211.456 288 436.8 288 225.28 0 384.128-208.064 436.8-288-52.608-79.872-211.456-288-436.8-288m0 64a224 224 0 1 1 0 448 224 224 0 0 1 0-448m0 64a160.19 160.19 0 0 0-160 160c0 88.192 71.744 160 160 160s160-71.808 160-160-71.744-160-160-160`),um=_f(`M876.8 156.8c0-9.6-3.2-16-9.6-22.4s-12.8-9.6-22.4-9.6-16 3.2-22.4 9.6L736 220.8c-64-32-137.6-51.2-224-60.8-160 16-288 73.6-377.6 176S0 496 0 512s48 73.6 134.4 176c22.4 25.6 44.8 48 73.6 67.2l-86.4 89.6c-6.4 6.4-9.6 12.8-9.6 22.4s3.2 16 9.6 22.4 12.8 9.6 22.4 9.6 16-3.2 22.4-9.6l704-710.4c3.2-6.4 6.4-12.8 6.4-22.4m-646.4 528Q115.2 579.2 76.8 512q43.2-72 153.6-172.8C304 272 400 230.4 512 224c64 3.2 124.8 19.2 176 44.8l-54.4 54.4C598.4 300.8 560 288 512 288c-64 0-115.2 22.4-160 64s-64 96-64 160c0 48 12.8 89.6 35.2 124.8L256 707.2c-9.6-6.4-19.2-16-25.6-22.4m140.8-96Q352 555.2 352 512c0-44.8 16-83.2 48-112s67.2-48 112-48c28.8 0 54.4 6.4 73.6 19.2zM889.599 336c-12.8-16-28.8-28.8-41.6-41.6l-48 48c73.6 67.2 124.8 124.8 150.4 169.6q-43.2 72-153.6 172.8c-73.6 67.2-172.8 108.8-284.8 115.2-51.2-3.2-99.2-12.8-140.8-28.8l-48 48c57.6 22.4 118.4 38.4 188.8 44.8 160-16 288-73.6 377.6-176S1024 528 1024 512s-48.001-73.6-134.401-176`,`M511.998 672c-12.8 0-25.6-3.2-38.4-6.4l-51.2 51.2c28.8 12.8 57.6 19.2 89.6 19.2 64 0 115.2-22.4 160-64 41.6-41.6 64-96 64-160 0-32-6.4-64-19.2-89.6l-51.2 51.2c3.2 12.8 6.4 25.6 6.4 38.4 0 44.8-16 83.2-48 112s-67.2 48-112 48`),dm=`<svg xmlns="http://www.w3.org/2000/svg" width="1em" height="1em" viewBox="0 0 20 20"><path fill="currentColor" d="M10 2.6 18 9.8h-2.1V17h-4.4v-4.4H8.5V17H4.1V9.8H2L10 2.6Zm0 1.8L5.3 9.8V15.8h2V11.4h5.4v4.4h2V9.8L10 4.4Z"/></svg>`,fm=`<svg xmlns="http://www.w3.org/2000/svg" width="1em" height="1em" viewBox="0 0 20 20">${ep}<path fill="${Z}" d="M14.85 0.85 15.95 4.05 19.15 5.15 15.95 6.25 14.85 9.45 13.75 6.25 10.55 5.15 13.75 4.05Z"/><path fill="${Z}" d="M17.55 8.35 18.15 10.15 19.95 10.75 18.15 11.35 17.55 13.15 16.95 11.35 15.15 10.75 16.95 10.15Z"/></svg>`,pm=np,mm=dp,hm=_p,gm=em,_m=tm,eh=lm,th=um,nh={select:`<svg xmlns="http://www.w3.org/2000/svg" width="1em" height="1em" viewBox="0 0 20 20"><path fill="currentColor" d="M10.4379 15.2979h.002l4.86-4.86-9.722-4.86 4.86 9.72Zm7.562-5.298-3.434 3.434 3.2 3.2-1.132 1.132-3.2-3.2-3.434 3.434-7.6-15.6 15.6 7.6Z"/></svg>`,pan:`<svg xmlns="http://www.w3.org/2000/svg" width="1em" height="1em" viewBox="0 0 20 20"><path fill="currentColor" d="M15.08 12.8537l.002-.002V5.5897c0-.422-.652-.414-.652 0v3.466c0 .938-1.482.95-1.482 0v-4.83c0-.414-.6381-.414-.6381 0h-.014v4.83c.014.95-1.482.95-1.482 0V3.4437c0-.42-.638-.414-.638 0v5.612c0 .95-1.494.95-1.494 0V4.2317c0-.408-.64-.42-.64 0v6.756c0 .802-1.094 1.088-1.494.388-.26-.446-.518-.892-.776-1.338-.338-.482-1.1-.15-.794.38.326.566.652 1.132.978 1.698.006.012.014.026.02.04.552.946 1.106 1.89 1.658 2.834.19.3.422.578.666.802h-.006c.672.61 1.528.964 2.418 1.052.888.06 1.7921-.124 2.5601-.612.3-.19.572-.416.816-.68.326-.368.57-.776.734-1.204.176-.482.258-.97.258-1.494Zm-.91-8.608-.004-.002c.958-.38 2.058.244 2.058 1.346v7.266c0 .652-.108 1.29-.332 1.894-.216.564-.53 1.114-.964 1.576-.318.34-.666.632-1.046.884-.978.612-2.1461.862-3.2601.774-1.128-.102-2.228-.564-3.098-1.352-.326-.292-.612-.646-.87-1.034-.558-.96-1.114-1.92-1.672-2.88l-.012-.028c-.326-.568-.652-1.138-.978-1.706-.59-1.018.068-2.186 1.156-2.336.536-.074 1.126.116 1.562.72.026.028.04.062.054.096.04.074.082.146.122.218V4.2337c0-1.176 1.244-1.788 2.202-1.278.42-1.278 2.378-1.264 2.792-.014.9721-.51 2.2221.102 2.2221 1.284v.06c.022-.014.046-.026.068-.04Z"/></svg>`,zoomExtent:tp,zoomSmart:fm,zoomBox:pm,measureDistance:ap,measureContinuous:op,measureAngle:sp,measureArc:lp,measureRadius:up,measureArea:cp,measureCoordinate:mm,clearMeasurements:pp,layer:`<svg xmlns="http://www.w3.org/2000/svg" width="1em" height="1em" viewBox="0 0 512 512"><path fill="none" stroke="currentColor" stroke-linecap="round" stroke-linejoin="round" stroke-width="32" d="m434.8 137.65l-149.36-68.1c-16.19-7.4-42.69-7.4-58.88 0L77.3 137.65c-17.6 8-17.6 21.09 0 29.09l148 67.5c16.89 7.7 44.69 7.7 61.58 0l148-67.5c17.52-8 17.52-21.1-.08-29.09M160 308.52l-82.7 37.11c-17.6 8-17.6 21.1 0 29.1l148 67.5c16.89 7.69 44.69 7.69 61.58 0l148-67.5c17.6-8 17.6-21.1 0-29.1l-79.94-38.47"/><path fill="none" stroke="currentColor" stroke-linecap="round" stroke-linejoin="round" stroke-width="32" d="m160 204.48l-82.8 37.16c-17.6 8-17.6 21.1 0 29.1l148 67.49c16.89 7.7 44.69 7.7 61.58 0l148-67.49c17.7-8 17.7-21.1.1-29.1L352 204.48"/></svg>`,layout:`<svg xmlns="http://www.w3.org/2000/svg" width="1em" height="1em" viewBox="0 0 20 20"><rect x="2" y="2" width="8.2" height="5" rx="1.2" fill="currentColor"/><rect x="2" y="8.5" width="8.2" height="9.5" rx="1.2" fill="currentColor"/><rect x="11.7" y="2" width="6.3" height="10" rx="1.2" fill="currentColor"/><rect x="11.7" y="13.5" width="6.3" height="4.5" rx="1.2" fill="currentColor"/></svg>`,zoomWindow:np,zoomOriginal:dm,zoomSaved:dm,layerOn:`<svg xmlns="http://www.w3.org/2000/svg" width="1em" height="1em" viewBox="0 0 20 20"><path fill="currentColor" d="M10.09 3.53 16.09 6.97 10.09 10.29 4.18 7 10.09 3.56M10.09 2.4 2.17 7 3.31 7.65 10.09 11.45 17 7.62 18.17 7 10.08 2.37 10.09 2.4Z"/><path fill="currentColor" d="M10.25 14.83 18.17 10.22 17 9.57 10.22 13.57 3.32 9.59 2.17 10.22 10.25 14.83Z"/><path fill="currentColor" d="M10.25 17.63 18.17 13 17 12.37 10.22 16.37 3.32 12.38 2.17 13 10.25 17.63Z"/></svg>`,layerOff:`<svg xmlns="http://www.w3.org/2000/svg" width="1em" height="1em" viewBox="0 0 20 20"><path fill="currentColor" d="M10.09 5.15 16.09 8.59 10.09 11.91 4.18 8.59 10.09 5.15ZM10.09 4 2.17 8.61 3.31 9.25 10.09 13.06 17 9.24 18.16 8.61 10.08 4 10.09 4Z"/><path fill="currentColor" d="M10.25 16.46 18.17 11.85 17 11.2 10.22 15.2 3.32 11.21 2.17 11.85 10.25 16.46Z"/><path fill="none" stroke="currentColor" stroke-width="1.25" stroke-linecap="round" d="M3.5 3.5 16.5 16.5"/></svg>`,language:`<svg xmlns="http://www.w3.org/2000/svg" width="1em" height="1em" viewBox="0 0 24 24"><path fill="currentColor" d="m18.5 10 4.4 11h-2.155l-1.201-3h-4.09l-1.199 3h-2.154L16.5 10h2zM10 2v2h6v2h-1.968a18.222 18.222 0 0 1-3.62 6.301 14.864 14.864 0 0 0 2.336 1.707l-.751 1.878A17.015 17.015 0 0 1 9 13.725 16.676 16.676 0 0 1 3.524 17.273l-.536-1.929a14.7 14.7 0 0 0 5.327-3.042A18.078 18.078 0 0 1 4.767 8h2.24A16.032 16.032 0 0 0 9 10.877 16.165 16.165 0 0 0 11.91 6.001L2 6V4h6V2h2zm7.5 10.885L16.253 16h2.492L17.5 12.885z"/></svg>`,osnap:`<svg xmlns="http://www.w3.org/2000/svg" width="1em" height="1em" viewBox="0 0 24 24"><path fill="currentColor" fill-rule="evenodd" d="M2.25 2.25h4.878v4.878H2.25V2.25Zm.978.978v2.924h2.924V3.228H3.228Z"/><path fill="currentColor" d="M5.175 20.773V7.128H4.204V21.75H21.75V4.204H7.128v.971H20.773v15.598H5.175Z"/></svg>`,orthoMode:`<svg xmlns="http://www.w3.org/2000/svg" width="1em" height="1em" viewBox="0 0 20 20"><path fill="currentColor" fill-rule="evenodd" d="M3 2H2v16h16v-1H8v-5H3V2zm0 11v4h4v-4H3z"/></svg>`,polarTracking:`<svg xmlns="http://www.w3.org/2000/svg" width="1em" height="1em" viewBox="0 0 20 20"><path fill="currentColor" fill-rule="evenodd" d="M16.98 11L18.5 11L18.5 10L16.98 10C16.86 8.13 16.05 6.44 14.8 5.2L16.88 2.83L16.12 2.17L14.05 4.54C12.79 3.57 11.21 3 9.5 3C5.36 3 2 6.36 2 10.5C2 14.64 5.36 18 9.5 18C13.47 18 16.73 14.91 16.98 11ZM15.98 10C15.86 8.43 15.18 7.01 14.14 5.95L10.6 10L15.98 10ZM13.39 5.29L8.4 11L15.98 11C15.73 14.36 12.92 17 9.5 17C5.91 17 3 14.09 3 10.5C3 6.91 5.91 4 9.5 4C10.96 4 12.31 4.48 13.39 5.29Z"/></svg>`,color:`<svg xmlns="http://www.w3.org/2000/svg" width="1em" height="1em" viewBox="0 0 24 24"><path fill="#e75958" d="M22 12H12l5 8.66A10 10 0 0 0 22 12Z"/><path fill="#814dff" d="M17 20.66 12 12 7 20.66A10 10 0 0 0 17 20.66Z"/><path fill="#13b0ce" d="M7 20.66 12 12H2A10 10 0 0 0 7 20.66Z"/><path fill="#4ecd83" d="M2 12H12L7 3.34A10 10 0 0 0 2 12Z"/><path fill="#ffc33f" d="M7 3.34 12 12l5-8.66A10 10 0 0 0 7 3.34Z"/><path fill="#ff9543" d="M17 3.34 12 12H22A10 10 0 0 0 17 3.34Z"/></svg>`,chevronUp:`<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 20 20" aria-hidden="true"><path fill="currentColor" d="M10 6.5 5.5 11h9L10 6.5Z"/></svg>`,chevronDown:`<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 20 20" aria-hidden="true"><path fill="currentColor" d="M10 13.5 14.5 9h-9L10 13.5Z"/></svg>`,measure:`<svg xmlns="http://www.w3.org/2000/svg" width="1em" height="1em" viewBox="0 0 20 20"><path fill="currentColor" fill-rule="evenodd" d="M1.5 7h17v6h-17ZM4.25 7h1v2.5h-1ZM7.5 7h.75v1.5H7.5ZM10.25 7h1v2.5h-1ZM13.5 7h.75v1.5H13.5ZM16.25 7h1v2.5h-1Z"/></svg>`,annotation:`<svg xmlns="http://www.w3.org/2000/svg" width="1em" height="1em" viewBox="0 0 20 20" fill="none" style="fill:none"><g fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round"><path d="M12.4 3.25H5.5A2.25 2.25 0 0 0 3.25 5.5v9A2.25 2.25 0 0 0 5.5 16.75h9A2.25 2.25 0 0 0 16.75 14.5V8.6"/><g transform="rotate(45 13.2 6.7)"><rect x="11.7" y="1.55" width="3" height="7.45" rx="1.45"/><path d="M11.7 3.2h3"/><path d="M11.7 9 13.2 12.15 14.7 9"/><rect x="12.8" y="7.05" width="0.8" height="1.2" rx="0.4"/></g></g></svg>`,markupCloud:hm,markupCallout:nm,markupText:rm,markupRect:gm,markupCircle:_m,markupArrow:im,markupStamp:am,markupPanel:om,measurementPanel:sm,markupImport:`<svg xmlns="http://www.w3.org/2000/svg" width="1em" height="1em" viewBox="0 0 20 20" fill="none" aria-hidden="true"><path stroke="currentColor" stroke-width="1.5" stroke-linejoin="round" stroke-linecap="round" d="M4.5 2h6.4L15.5 6.6V16.5A1.5 1.5 0 0 1 14 18H4.5A1.5 1.5 0 0 1 3 16.5V3.5A1.5 1.5 0 0 1 4.5 2z"/><path stroke="currentColor" stroke-width="1.5" stroke-linejoin="round" stroke-linecap="round" d="M10.9 2v4.6h4.6"/><path stroke="currentColor" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round" d="M10 5.8v6M7.2 9.6 10 12.5l2.8-2.9"/></svg>`,markupExport:`<svg xmlns="http://www.w3.org/2000/svg" width="1em" height="1em" viewBox="0 0 20 20" fill="none" aria-hidden="true"><path stroke="currentColor" stroke-width="1.5" stroke-linejoin="round" stroke-linecap="round" d="M15.5 2H9.1L4.5 6.6V16.5A1.5 1.5 0 0 0 6 18h9.5A1.5 1.5 0 0 0 17 16.5V3.5A1.5 1.5 0 0 0 15.5 2z"/><path stroke="currentColor" stroke-width="1.5" stroke-linejoin="round" stroke-linecap="round" d="M9.1 2v4.6H4.5"/><path stroke="currentColor" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round" d="M10 14.2V8M7.2 10.4 10 7.5l2.8 2.9"/></svg>`,markupShow:eh,markupHide:th,markupVisibility:th,clearMarkups:cm,settings:`<svg xmlns="http://www.w3.org/2000/svg" width="1em" height="1em" viewBox="0 0 20 20"><path fill="currentColor" d="M8.08 2.1h3.84l.32 1.52a6.4 6.4 0 0 1 1.36.78l1.48-.64 1.92 1.92-.64 1.48c.3.42.54.88.78 1.36l1.52.32v3.84l-1.52.32a6.4 6.4 0 0 1-.78 1.36l.64 1.48-1.92 1.92-1.48-.64a6.4 6.4 0 0 1-1.36.78l-.32 1.52H8.08l-.32-1.52a6.4 6.4 0 0 1-1.36-.78l-1.48.64-1.92-1.92.64-1.48a6.4 6.4 0 0 1-.78-1.36L1.34 11.92V8.08l1.52-.32c.24-.48.48-.94.78-1.36l-.64-1.48 1.92-1.92 1.48.64c.42-.3.88-.54 1.36-.78L8.08 2.1ZM10 7.2A2.8 2.8 0 1 0 10 12.8 2.8 2.8 0 0 0 10 7.2Z"/></svg>`,simulatedMouse:`<svg xmlns="http://www.w3.org/2000/svg" width="1em" height="1em" viewBox="0 0 20 20"><path fill="none" stroke="currentColor" stroke-width="1.5" d="M10 2.5v6M7 5.5h6"/><circle cx="10" cy="14.5" r="3.2" fill="none" stroke="currentColor" stroke-width="1.5"/><circle cx="10" cy="14.5" r="1.1" fill="currentColor"/></svg>`,switchBg:`<svg xmlns="http://www.w3.org/2000/svg" width="1em" height="1em" viewBox="0 0 24 24"><rect x="3" y="3" width="7" height="7" fill="currentColor"/><rect x="14" y="14" width="7" height="7" fill="none" stroke="currentColor" stroke-width="1"/><path d="M12 4a8 8 0 0 1 7.25 7.25" fill="none" stroke="currentColor" stroke-width="1" stroke-linecap="round"/><path d="M20.75 10 L17.25 10 L19 12.5 Z" fill="currentColor"/><path d="M12 20a8 8 0 0 1-8-8" fill="none" stroke="currentColor" stroke-width="1" stroke-linecap="round"/><path d="M6 14 L2.5 14 L4 11 Z" fill="currentColor"/></svg>`,themeLight:`<svg xmlns="http://www.w3.org/2000/svg" width="1em" height="1em" viewBox="0 0 20 20"><circle cx="10" cy="10" r="4" fill="currentColor"/><path fill="none" stroke="currentColor" stroke-width="1.5" d="M10 2v2M10 16v2M2 10h2M16 10h2M4.2 4.2l1.4 1.4M14.4 14.4l1.4 1.4M4.2 15.8l1.4-1.4M14.4 5.6l1.4-1.4"/></svg>`,themeDark:`<svg xmlns="http://www.w3.org/2000/svg" width="1em" height="1em" viewBox="0 0 20 20"><path fill="currentColor" d="M10 3a7 7 0 1 0 0 14 9 9 0 0 1 0-14Z"/></svg>`},rh=[90,45,30,23,18,10,5],ih=`
  :root {
    --mlcad-ui-bg: rgba(24, 26, 30, 0.94);
    --mlcad-ui-bg-elevated: rgba(32, 35, 40, 0.98);
    --mlcad-ui-border: rgba(255, 255, 255, 0.1);
    --mlcad-ui-text: #e8eaed;
    --mlcad-ui-muted: #9aa0a6;
    --mlcad-accent: #08e8de;
    --mlcad-accent-active: #1a8cff;
    /* Shared measure-tool SVGs read --el-color-primary (Element Plus in cad-viewer). */
    --el-color-primary: var(--mlcad-accent);
    --ml-ui-accent: var(--mlcad-accent);
    --ml-ui-bg: var(--mlcad-ui-bg);
    --ml-ui-bg-elevated: var(--mlcad-ui-bg-elevated);
    --ml-ui-border: var(--mlcad-ui-border);
    --ml-ui-text: var(--mlcad-ui-text);
    --ml-ui-muted: var(--mlcad-ui-muted);
    --mlcad-tool-btn-active-border: rgba(26, 140, 255, 0.55);
    --mlcad-tool-btn-active-bg: rgba(26, 140, 255, 0.22);
    --mlcad-measure-accent: #08e8de;
    --mlcad-measure-accent-border: rgba(8, 232, 222, 0.45);
    --mlcad-measure-accent-fill: rgba(8, 232, 222, 0.2);
    --mlcad-markup-accent: #e53935;
    --mlcad-markup-accent-border: rgba(229, 57, 53, 0.45);
    --mlcad-shadow: 0 8px 28px rgba(0, 0, 0, 0.45);
    --mlcad-toolbar-width: 44px;
    --mlcad-drawer-width: 220px;
    --mlcad-drawer-gap: 8px;
    --mlcad-ui-inset: 12px;
    --mlcad-review-max-height: calc(100vh - 2 * var(--mlcad-ui-inset) - 48px);
    --mlcad-z-chrome: 7;
    /* Drawing overlays stay under chrome, session panel, and modal dialogs. */
    --mlcad-z-measure: 1;
    --mlcad-z-markup: 2;
    --ml-ui-grip-size: 8px;
    --ml-ui-grip-normal: #0080ff;
    --ml-ui-grip-hot: #ff0000;
  }
  html, body {
    margin: 0; height: 100%; overflow: hidden;
    background: #121418;
    font-family: "Segoe UI", system-ui, -apple-system, sans-serif;
    color: var(--mlcad-ui-text);
  }
  #mlcad-root { position: relative; width: 100%; height: 100%; }
  #mlcad-canvas-host {
    position: absolute;
    inset: 0;
    min-width: 0;
    min-height: 0;
    -webkit-touch-callout: none;
    -webkit-tap-highlight-color: transparent;
  }
  #mlcad-canvas-host canvas,
  #mlcad-root > canvas {
    display: block;
    width: 100%;
    height: 100%;
    touch-action: none;
    -webkit-user-select: none;
    user-select: none;
    -webkit-touch-callout: none;
    -webkit-tap-highlight-color: transparent;
  }

  .mlcad-snap-loupe {
    position: absolute;
    left: 8px;
    top: 8px;
    width: 128px;
    height: 128px;
    box-sizing: border-box;
    border: 2px solid var(--mlcad-measure-accent, #08e8de);
    border-radius: 2px;
    pointer-events: none;
    z-index: 8;
    overflow: hidden;
    box-shadow: var(--mlcad-shadow);
  }

  html[data-mlcad-theme="light"] {
    --mlcad-ui-bg: rgba(255, 255, 255, 0.94);
    --mlcad-ui-bg-elevated: rgba(248, 249, 250, 0.98);
    --mlcad-ui-border: rgba(0, 0, 0, 0.12);
    --mlcad-ui-text: #202124;
    --mlcad-ui-muted: #5f6368;
    --mlcad-shadow: 0 8px 28px rgba(0, 0, 0, 0.18);
  }
  html[data-mlcad-theme="light"],
  html[data-mlcad-theme="light"] body {
    background: #e8eaed;
    color: var(--mlcad-ui-text);
  }

  #mlcad-sidebar {
    position: absolute;
    left: var(--mlcad-ui-inset);
    top: 50%;
    z-index: var(--mlcad-z-chrome);
    transform: translateY(-50%);
    display: flex;
    align-items: flex-start;
    gap: var(--mlcad-drawer-gap);
    max-width: calc(100% - 2 * var(--mlcad-ui-inset));
    box-sizing: border-box;
    pointer-events: none;
  }
  #mlcad-sidebar > * { pointer-events: auto; }

  #mlcad-toolbar {
    flex-shrink: 0;
    display: flex;
    flex-direction: column;
    align-items: stretch;
    padding: 0;
    background: transparent;
    border: none;
    border-radius: 0;
    box-shadow: none;
    backdrop-filter: none;
  }
  /* AcUiToolbar chrome replaces the old .mlcad-tool-btn shell styles. */
  #mlcad-toolbar .ml-ex-ui-toolbar {
    position: relative !important;
    inset: auto !important;
    left: auto !important;
    top: auto !important;
    right: auto !important;
    bottom: auto !important;
    transform: none !important;
    background: var(--mlcad-ui-bg);
    border: 1px solid var(--mlcad-ui-border);
    border-radius: 8px;
    box-shadow: var(--mlcad-shadow);
    backdrop-filter: blur(12px);
    --ml-ex-ui-toolbar-btn-size: var(--mlcad-toolbar-width);
  }
  #mlcad-toolbar .ml-ex-ui-toolbar.is-left,
  #mlcad-toolbar .ml-ex-ui-toolbar.is-right {
    flex-direction: column;
  }
  #mlcad-toolbar .ml-ex-ui-toolbar.is-bottom,
  #mlcad-toolbar .ml-ex-ui-toolbar.is-top {
    flex-direction: row;
    width: 100%;
    box-sizing: border-box;
  }
  #mlcad-sidebar > #mlcad-toolbar.ml-ex-ui-toolbar-host {
    display: flex;
    flex-direction: column;
    align-items: stretch;
  }
  /* Phone strips mount on #mlcad-root so they can sit above the bottom bar. */
  #mlcad-root > .ml-ex-ui-subtoolbar {
    z-index: calc(var(--mlcad-z-chrome) + 1);
  }
  .mlcad-tool-btn {
    position: relative;
    display: flex; flex-direction: column; align-items: center; justify-content: center;
    gap: 2px;
    width: var(--mlcad-toolbar-width); height: var(--mlcad-toolbar-width);
    margin: 0; padding: 0;
    border: 1px solid transparent;
    border-radius: 6px;
    background: transparent;
    color: var(--mlcad-ui-text);
    cursor: pointer;
    transition: background 0.15s ease, border-color 0.15s ease, color 0.15s ease;
  }
  .mlcad-tool-btn:hover {
    background: rgba(255, 255, 255, 0.08);
    border-color: var(--mlcad-ui-border);
  }
  .mlcad-tool-btn.active,
  .mlcad-tool-btn.is-menu-open {
    background: var(--mlcad-tool-btn-active-bg);
    border-color: var(--mlcad-tool-btn-active-border);
    color: #fff;
  }
  .mlcad-tool-btn-icon {
    display: inline-flex;
    align-items: center;
    justify-content: center;
    width: 20px;
    height: 20px;
    flex-shrink: 0;
  }
  .mlcad-tool-btn-icon svg,
  .mlcad-tool-btn svg {
    width: 20px; height: 20px; display: block; flex-shrink: 0;
  }
  .mlcad-tool-btn-label {
    display: none;
    max-width: 100%;
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
    font-size: 10px;
    line-height: 1.2;
    text-align: center;
    pointer-events: none;
  }
  /* Settings is always on the bar (desktop/pad/phone); language lives under it. */
  /* Flyout mark: opaque corner triangle (cad-simple-ui-plugin is-left style). */
  .mlcad-tool-btn.has-children::after {
    content: '';
    position: absolute;
    right: 1px;
    bottom: 1px;
    width: 6px;
    height: 6px;
    background: currentColor;
    clip-path: polygon(100% 100%, 0 100%, 100% 0);
    pointer-events: none;
  }
  .mlcad-dropdown {
    position: fixed;
    z-index: 40;
    min-width: 180px;
    max-width: min(280px, calc(100vw - 24px));
    max-height: min(360px, calc(100vh - 24px));
    overflow-y: auto;
    padding: 4px;
    background: var(--mlcad-ui-bg-elevated);
    border: 1px solid var(--mlcad-ui-border);
    border-radius: 8px;
    box-shadow: var(--mlcad-shadow);
    backdrop-filter: blur(12px);
  }
  .mlcad-dropdown-item {
    display: flex;
    align-items: center;
    gap: 8px;
    width: 100%;
    box-sizing: border-box;
    margin: 0;
    padding: 6px 8px;
    border: none;
    border-radius: 5px;
    background: transparent;
    color: var(--mlcad-ui-text);
    font-size: 12px;
    font-weight: 500;
    text-align: left;
    cursor: pointer;
  }
  .mlcad-dropdown-item:hover {
    background: rgba(255, 255, 255, 0.08);
  }
  .mlcad-dropdown-item.active,
  .mlcad-dropdown-item.is-toggled {
    background: rgba(26, 140, 255, 0.22);
    color: #fff;
  }
  .mlcad-dropdown-icon {
    display: inline-flex;
    width: 18px;
    height: 18px;
    flex-shrink: 0;
    align-items: center;
    justify-content: center;
  }
  .mlcad-dropdown-icon svg {
    width: 18px;
    height: 18px;
    display: block;
  }
  .mlcad-dropdown-label {
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
  }
  .mlcad-dropdown-separator {
    height: 1px;
    margin: 4px 6px;
    background: var(--mlcad-ui-border);
  }
  #mlcad-toolbar-toggle {
    height: calc(var(--mlcad-toolbar-width) / 2);
    margin-top: -4px;
    margin-bottom: -4px;
    border-radius: 4px;
  }
  #mlcad-toolbar-toggle svg {
    width: calc(var(--mlcad-toolbar-width) / 2);
    height: calc(var(--mlcad-toolbar-width) / 2);
  }
  .mlcad-tool-separator {
    height: 1px;
    margin: 4px 8px;
    background: var(--mlcad-ui-border);
  }
  .mlcad-locale-option-badge {
    display: inline-flex;
    align-items: center;
    justify-content: center;
    width: 100%;
    height: 100%;
    font-size: 12px;
    font-weight: 700;
    line-height: 1;
    letter-spacing: -0.04em;
    user-select: none;
  }
  #mlcad-zoom-window-rect,
  #mlcad-selection-rect {
    position: fixed;
    z-index: 25;
    box-sizing: border-box;
    pointer-events: none;
    border: 1px dashed var(--mlcad-accent, #08e8de);
    background: rgba(8, 232, 222, 0.12);
  }
  #mlcad-zoom-window-rect[hidden],
  #mlcad-selection-rect[hidden] { display: none; }
  #mlcad-selection-rect[data-mode='window'] {
    border-style: solid;
    border-color: #00ff5a;
    background: rgba(64, 158, 255, 0.12);
  }
  #mlcad-selection-rect[data-mode='crossing'] {
    border-style: dashed;
    border-color: #00d1ff;
    background: rgba(64, 158, 255, 0.12);
  }

  #mlcad-layer-drawer,
  #mlcad-review-drawer,
  #mlcad-measure-drawer {
    flex-shrink: 1;
    min-width: 0;
    width: var(--mlcad-drawer-width);
    max-height: min(420px, var(--mlcad-review-max-height));
    display: flex; flex-direction: column;
    background: var(--mlcad-ui-bg-elevated);
    border: 1px solid var(--mlcad-ui-border);
    border-radius: 8px;
    box-shadow: var(--mlcad-shadow);
    backdrop-filter: blur(12px);
    overflow: hidden;
    box-sizing: border-box;
  }
  #mlcad-markup-strip-wrap {
    position: relative;
  }
  #mlcad-review-drawer {
    position: absolute;
    left: 100%;
    top: 0;
    margin-left: var(--mlcad-drawer-gap);
    width: min(320px, calc(100vw - 2 * var(--mlcad-ui-inset) - var(--mlcad-toolbar-width) - var(--mlcad-drawer-gap)));
    height: 100%;
    max-height: var(--mlcad-review-max-height);
  }
  #mlcad-layer-drawer[hidden],
  #mlcad-review-drawer[hidden],
  #mlcad-measure-drawer[hidden] { display: none; }

  .mlcad-drawer-header {
    display: flex; align-items: center; justify-content: space-between;
    gap: 6px; padding: 8px 10px;
    border-bottom: 1px solid var(--mlcad-ui-border);
    font-size: 13px; font-weight: 600;
  }
  .mlcad-drawer-close {
    width: 28px; height: 28px; padding: 0;
    border: none; border-radius: 4px;
    background: transparent; color: var(--mlcad-ui-muted);
    cursor: pointer; font-size: 18px; line-height: 1;
  }
  .mlcad-drawer-close:hover {
    background: rgba(255, 255, 255, 0.08); color: var(--mlcad-ui-text);
  }

  .mlcad-drawer-sheet-chrome {
    display: none;
    position: relative;
  }
  .mlcad-drawer-grabber {
    flex: 1 1 auto;
    display: flex;
    align-items: center;
    justify-content: center;
    min-height: 20px;
    cursor: ns-resize;
    touch-action: none;
  }
  .mlcad-drawer-grabber::before {
    content: '';
    position: absolute;
    left: 50%;
    top: 50%;
    transform: translate(-50%, -50%);
    width: 36px;
    height: 4px;
    border-radius: 2px;
    background: var(--mlcad-ui-muted);
    opacity: 0.75;
  }
  .mlcad-drawer-sheet-close {
    width: 36px; height: 28px; padding: 0;
    border: none; background: transparent;
    color: var(--mlcad-ui-muted); cursor: pointer;
    display: inline-flex; align-items: center; justify-content: center;
    flex: 0 0 auto;
    position: relative;
    z-index: 1;
  }
  .mlcad-drawer-sheet-close:hover { color: var(--mlcad-ui-text); }
  .mlcad-drawer-sheet-close svg { width: 18px; height: 18px; }

  .mlcad-layer-actions {
    display: flex; gap: 4px; padding: 6px 8px;
    border-bottom: 1px solid var(--mlcad-ui-border);
  }
  .mlcad-layer-action-btn {
    flex: 1; display: inline-flex; align-items: center; justify-content: center; gap: 6px;
    min-height: 30px; padding: 4px 8px;
    border: 1px solid var(--mlcad-ui-border);
    border-radius: 5px;
    background: rgba(255, 255, 255, 0.04);
    color: var(--mlcad-ui-text);
    font-size: 12px; cursor: pointer;
  }
  .mlcad-layer-action-btn:hover { background: rgba(255, 255, 255, 0.1); }
  .mlcad-layer-action-btn svg { width: 14px; height: 14px; flex-shrink: 0; }

  #mlcad-layer-list {
    flex: 1; overflow: auto; padding: 4px 0;
  }
  .mlcad-layer-item {
    display: grid;
    grid-template-columns: auto auto 1fr auto;
    align-items: center; gap: 6px;
    padding: 5px 8px;
    font-size: 12px; cursor: pointer;
  }
  .mlcad-layer-item:hover { background: rgba(255, 255, 255, 0.05); }
  .mlcad-layer-item input { margin: 0; cursor: pointer; }
  .mlcad-layer-swatch {
    width: 12px; height: 12px; border-radius: 2px;
    border: 1px solid rgba(255, 255, 255, 0.28);
  }
  .mlcad-layer-name {
    overflow: hidden; text-overflow: ellipsis; white-space: nowrap;
  }
  .mlcad-layer-zoom {
    display: flex; align-items: center; justify-content: center;
    width: 22px; height: 22px; padding: 0;
    border: 1px solid transparent; border-radius: 4px;
    background: transparent; color: var(--mlcad-ui-muted);
    cursor: pointer;
  }
  .mlcad-layer-zoom svg {
    width: 14px; height: 14px; display: block;
  }
  .mlcad-layer-zoom:hover:not(:disabled) {
    color: var(--mlcad-accent);
    border-color: var(--mlcad-ui-border);
    background: rgba(255, 255, 255, 0.06);
  }
  .mlcad-layer-zoom:disabled { opacity: 0.35; cursor: not-allowed; }

  .mlcad-review-toolbar {
    display: flex; gap: 6px; align-items: center;
    padding: 6px 8px;
    border-bottom: 1px solid var(--mlcad-ui-border);
  }
  .mlcad-review-search {
    flex: 1; min-width: 0;
    box-sizing: border-box;
    padding: 4px 8px;
    border: 1px solid var(--mlcad-ui-border);
    border-radius: 4px;
    background: rgba(255, 255, 255, 0.04);
    color: var(--mlcad-ui-text);
    font-size: 12px;
  }
  .mlcad-review-clear,
  .mlcad-review-zoom,
  .mlcad-review-delete {
    flex: 0 0 auto;
    padding: 4px 8px;
    border: 1px solid var(--mlcad-ui-border);
    border-radius: 4px;
    background: rgba(255, 255, 255, 0.04);
    color: var(--mlcad-ui-text);
    font-size: 12px; cursor: pointer;
  }
  .mlcad-review-clear:disabled { opacity: 0.5; cursor: default; }
  .mlcad-review-delete { color: #f56c6c; border-color: rgba(245, 108, 108, 0.55); }
  .mlcad-review-table-wrap { flex: 1 1 auto; min-height: 0; overflow: auto; }
  .mlcad-review-table {
    width: 100%; border-collapse: collapse; font-size: 12px;
  }
  .mlcad-review-table th,
  .mlcad-review-table td {
    padding: 4px 8px; text-align: left;
    border-bottom: 1px solid var(--mlcad-ui-border);
    overflow: hidden; text-overflow: ellipsis; white-space: nowrap;
    max-width: 90px;
  }
  .mlcad-review-table tr.is-selected td {
    background: rgba(26, 140, 255, 0.22);
  }
  .mlcad-review-table tr { cursor: pointer; }
  .mlcad-review-empty td { text-align: center; color: var(--mlcad-ui-muted); cursor: default; }
  .mlcad-review-detail {
    flex: 0 1 auto;
    max-height: 52%;
    overflow: auto;
    border-top: 1px solid var(--mlcad-ui-border);
    padding: 8px 10px 14px;
    display: flex; flex-direction: column; gap: 6px;
    box-sizing: border-box;
  }
  .mlcad-review-detail[hidden] { display: none; }
  .mlcad-review-detail-header {
    display: flex; align-items: center; justify-content: space-between; gap: 4px;
  }
  .mlcad-review-detail-title { font-weight: 600; font-size: 12px; }
  .mlcad-review-detail-close {
    flex-shrink: 0;
    width: 24px; height: 24px; padding: 0;
    border: none; border-radius: 4px;
    background: transparent; color: var(--mlcad-ui-muted);
    cursor: pointer; font-size: 16px; line-height: 1;
  }
  .mlcad-review-detail-close:hover {
    background: rgba(255, 255, 255, 0.08); color: var(--mlcad-ui-text);
  }
  .mlcad-review-field { display: flex; flex-direction: column; gap: 2px; }
  .mlcad-review-field-label { font-size: 11px; color: var(--mlcad-ui-muted); }
  .mlcad-review-status,
  .mlcad-review-author,
  .mlcad-review-text,
  .mlcad-review-comment {
    box-sizing: border-box; width: 100%;
    padding: 4px 6px;
    border: 1px solid var(--mlcad-ui-border);
    border-radius: 4px;
    background: rgba(255, 255, 255, 0.04);
    color: var(--mlcad-ui-text);
    font-size: 12px;
  }
  .mlcad-review-author:disabled { opacity: 0.7; }
  .mlcad-review-comment { min-height: 44px; resize: vertical; }
  .mlcad-review-detail-actions { display: flex; gap: 6px; margin-top: 2px; }

  .mlcad-measure-toolbar {
    display: flex; gap: 8px; align-items: center;
    padding: 8px 10px; border-bottom: 1px solid var(--mlcad-ui-border);
  }
  .mlcad-measure-filter {
    flex: 1 1 auto; min-width: 0;
    display: flex; overflow: hidden;
    border: 1px solid var(--mlcad-ui-border); border-radius: 4px;
  }
  .mlcad-measure-filter-btn {
    flex: 1 1 0; min-width: 0; padding: 4px 2px;
    border: none; border-right: 1px solid var(--mlcad-ui-border);
    background: transparent; color: var(--mlcad-ui-text);
    font: inherit; font-size: 11px; cursor: pointer;
    white-space: nowrap; overflow: hidden; text-overflow: ellipsis;
  }
  .mlcad-measure-filter-btn:last-child { border-right: none; }
  .mlcad-measure-filter-btn:hover:not(.is-active) {
    background: rgba(255, 255, 255, 0.06);
  }
  .mlcad-measure-filter-btn.is-active {
    background: rgba(8, 232, 222, 0.18);
  }
  .mlcad-measure-clear,
  .mlcad-measure-row-delete {
    border: 1px solid var(--mlcad-ui-border); border-radius: 4px;
    background: rgba(255, 255, 255, 0.04); color: var(--mlcad-ui-text);
    padding: 4px 8px; font-size: 12px; cursor: pointer;
  }
  .mlcad-measure-clear:disabled { opacity: 0.5; cursor: default; }
  .mlcad-measure-row-delete { color: #f56c6c; border-color: rgba(245, 108, 108, 0.55); padding: 2px 6px; font-size: 11px; }
  .mlcad-measure-table-wrap { flex: 1 1 auto; min-height: 0; overflow: auto; }
  .mlcad-measure-table { width: 100%; border-collapse: collapse; table-layout: fixed; }
  .mlcad-measure-table th,
  .mlcad-measure-table td {
    padding: 6px 8px; text-align: left; font-size: 12px;
    border-bottom: 1px solid var(--mlcad-ui-border);
    overflow: hidden; text-overflow: ellipsis; white-space: nowrap;
  }
  .mlcad-measure-table tr.is-selected td {
    background: rgba(8, 232, 222, 0.12);
  }
  .mlcad-measure-table tr { cursor: pointer; }
  .mlcad-measure-empty td { text-align: center; color: var(--mlcad-ui-muted); cursor: default; }
  #mlcad-measure-strip-wrap { position: relative; }
  #mlcad-measure-drawer {
    position: absolute;
    left: 100%;
    top: 0;
    margin-left: var(--mlcad-drawer-gap);
    width: min(320px, calc(100vw - 2 * var(--mlcad-ui-inset) - var(--mlcad-toolbar-width) - var(--mlcad-drawer-gap)));
    height: 100%;
    max-height: var(--mlcad-review-max-height);
  }

  /*
   * Top canvas chrome: message bar + expiry share one row. Shortcut toolbar
   * and snap loupe stack below (see AcExHtmlTopChrome / ShortCutToolbar /
   * SnapLoupeMath).
   */
  #mlcad-top-chrome {
    position: absolute;
    left: 12px;
    right: 12px;
    top: 10px;
    z-index: var(--mlcad-z-chrome);
    display: flex;
    align-items: flex-start;
    gap: 8px;
    box-sizing: border-box;
    pointer-events: none;
  }
  #mlcad-status-bar {
    position: relative;
    flex: 1 1 auto;
    min-width: 0;
    /* Block layout so text-overflow: ellipsis works on direct textContent. */
    display: block;
    min-height: 28px;
    line-height: 28px;
    padding: 0 12px;
    border: 1px solid rgba(0, 0, 0, 0.12);
    border-radius: 6px;
    background: var(--mlcad-accent);
    color: #0b1f1e;
    font-size: 12px;
    font-weight: 600;
    box-shadow: 0 2px 12px rgba(0, 0, 0, 0.35);
    backdrop-filter: blur(10px);
    pointer-events: none;
    opacity: 1;
    transform: translateY(0);
    transition: opacity 0.18s ease, transform 0.18s ease;
    /* Shrink before the expiry badge; clip with an ellipsis when too narrow. */
    overflow: hidden;
    white-space: nowrap;
    text-overflow: ellipsis;
  }
  #mlcad-status-bar:empty,
  #mlcad-status-bar[hidden] {
    display: none;
    opacity: 0;
    transform: translateY(-6px);
  }

  /* Session panel DOM/CSS comes from shared AcUiMobileSessionPanel. */
  #mlcad-root {
    --ml-mobile-cmd-collapsed-height: var(--mlcad-toolbar-phone-height, 56px);
  }
  .ml-mobile-cmd-panel {
    z-index: calc(var(--mlcad-z-chrome) + 3);
  }

  #mlcad-sidebar.mlcad-sidebar--collapsed #mlcad-snap-strip-wrap,
  #mlcad-sidebar.mlcad-sidebar--collapsed #mlcad-measure-strip-wrap,
  #mlcad-sidebar.mlcad-sidebar--collapsed #mlcad-markup-strip-wrap,
  #mlcad-sidebar.mlcad-sidebar--collapsed #mlcad-zoom-strip-wrap,
  #mlcad-sidebar.mlcad-sidebar--collapsed #mlcad-settings-strip-wrap,
  #mlcad-sidebar.mlcad-sidebar--collapsed #mlcad-locale-strip-wrap,
  #mlcad-sidebar.mlcad-sidebar--collapsed #mlcad-layer-drawer,
  #mlcad-sidebar.mlcad-sidebar--collapsed #mlcad-review-drawer,
  #mlcad-sidebar.mlcad-sidebar--collapsed #mlcad-measure-drawer {
    display: none !important;
  }
  #mlcad-sidebar.mlcad-sidebar--collapsed #mlcad-toolbar .mlcad-tool-btn:not(#mlcad-toolbar-toggle) {
    display: none;
  }
  #mlcad-sidebar.mlcad-sidebar--collapsed #mlcad-toolbar .mlcad-tool-separator {
    display: none;
  }

  #mlcad-snap-strip-wrap,
  #mlcad-measure-strip-wrap,
  #mlcad-markup-strip-wrap,
  #mlcad-zoom-strip-wrap,
  #mlcad-settings-strip-wrap,
  #mlcad-locale-strip-wrap {
    flex-shrink: 0;
    min-width: 0;
    display: flex;
    flex-direction: row;
    align-items: flex-start;
    gap: var(--mlcad-drawer-gap);
  }
  #mlcad-snap-strip-wrap[hidden],
  #mlcad-measure-strip-wrap[hidden],
  #mlcad-markup-strip-wrap[hidden],
  #mlcad-zoom-strip-wrap[hidden],
  #mlcad-settings-strip-wrap[hidden],
  #mlcad-locale-strip-wrap[hidden] { display: none; }

  #mlcad-snap-strip,
  #mlcad-measure-strip,
  #mlcad-markup-strip,
  #mlcad-zoom-strip,
  #mlcad-settings-strip,
  #mlcad-locale-strip {
    flex-shrink: 0;
    display: flex;
    flex-direction: column;
    align-items: stretch;
    gap: 4px;
    padding: 6px;
    background: var(--mlcad-ui-bg);
    border: 1px solid var(--mlcad-ui-border);
    border-radius: 8px;
    box-shadow: var(--mlcad-shadow);
    backdrop-filter: blur(12px);
  }
  /* Pad/desktop: same button size as the parent bar so a vertical strip
     matches its width and a horizontal strip matches its height. */
  #mlcad-snap-strip .mlcad-tool-btn,
  #mlcad-measure-strip .mlcad-tool-btn,
  #mlcad-markup-strip .mlcad-tool-btn,
  #mlcad-zoom-strip .mlcad-tool-btn,
  #mlcad-settings-strip .mlcad-tool-btn,
  #mlcad-locale-strip .mlcad-tool-btn {
    width: var(--mlcad-toolbar-width);
    height: var(--mlcad-toolbar-width);
  }
  #mlcad-measure-strip .mlcad-tool-separator,
  #mlcad-markup-strip .mlcad-tool-separator {
    margin: 2px 4px;
  }

  #mlcad-polar-angles {
    flex-shrink: 0;
    display: inline-flex;
    flex-direction: column;
    align-items: stretch;
    gap: 4px;
    padding: 6px;
    max-width: min(280px, calc(100vw - 2 * var(--mlcad-ui-inset) - 3 * var(--mlcad-toolbar-width) - 3 * var(--mlcad-drawer-gap)));
    background: var(--mlcad-ui-bg);
    border: 1px solid var(--mlcad-ui-border);
    border-radius: 8px;
    box-shadow: var(--mlcad-shadow);
    backdrop-filter: blur(12px);
  }
  #mlcad-polar-angles[hidden] { display: none; }

  .mlcad-color-input {
    position: absolute;
    width: 0;
    height: 0;
    opacity: 0;
    pointer-events: none;
  }
  .mlcad-settings-option-btn {
    width: 100%;
    box-sizing: border-box;
    height: var(--mlcad-toolbar-width);
    justify-content: flex-start;
    gap: 8px;
    padding: 0 10px;
    font-size: 11px;
    font-weight: 500;
  }
  .mlcad-settings-option-indicator {
    flex-shrink: 0;
    width: 10px;
    height: 10px;
    border: 1px solid var(--mlcad-ui-muted);
    border-radius: 2px;
    box-sizing: border-box;
    transition: background 0.15s ease, border-color 0.15s ease;
  }
  .mlcad-settings-option-btn.active .mlcad-settings-option-indicator {
    background: var(--mlcad-accent);
    border-color: var(--mlcad-accent);
  }
  .mlcad-settings-option-text {
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
    pointer-events: none;
    line-height: 1.2;
  }

  #mlcad-measure-overlays {
    position: absolute;
    inset: 0;
    pointer-events: none;
    z-index: var(--mlcad-z-measure);
    overflow: hidden;
  }
  .mlcad-measure-canvas {
    position: absolute;
    left: 0;
    top: 0;
    z-index: 1;
    pointer-events: none;
  }
  .mlcad-measure-dot {
    position: absolute;
    z-index: 3;
    /* em size tracks the paired badge font-size (set inline on the dot) */
    font-size: 12px;
    width: 0.55em;
    height: 0.55em;
    min-width: 5px;
    min-height: 5px;
    border-radius: 50%;
    background: var(--mlcad-measure-accent);
    border: 0.12em solid rgba(255, 255, 255, 0.9);
    box-sizing: border-box;
    transform: translate(-50%, -50%);
    visibility: hidden;
    pointer-events: none;
    cursor: grab;
  }
  .mlcad-measure-dot.mlcad-measure-selected {
    visibility: visible;
    pointer-events: auto;
    /* Hard ring at half original em thickness + soft glow */
    box-shadow:
      0 0 0 0.06em rgba(255, 213, 79, 0.75),
      0 0 0.35em rgba(255, 213, 79, 0.9),
      0 0 0.7em rgba(255, 213, 79, 0.5);
  }
  #mlcad-measure-overlays.mlcad-grip-dragging .mlcad-measure-dot {
    visibility: hidden !important;
    pointer-events: none !important;
  }
  .mlcad-measure-badge {
    position: absolute;
    z-index: 2;
    /* em padding/radius/border so the capsule scales with font-size */
    padding: 0.25em 0.833em;
    border-radius: 1.167em;
    background: var(--mlcad-ui-bg-elevated);
    border: 0.083em solid var(--mlcad-measure-accent-border);
    color: var(--mlcad-measure-accent);
    font-size: 12px;
    font-weight: 600;
    white-space: nowrap;
    transform: translate(-50%, -50%);
    box-shadow: 0 2px 8px rgba(0, 0, 0, 0.35);
    pointer-events: none;
  }
  .mlcad-measure-badge--coordinate {
    /* em so the lift tracks the capsule when text height changes. */
    transform: translate(-50%, calc(-50% - 1.231em));
  }
  .mlcad-measure-badge.mlcad-measure-selected {
    /* Hard ring at half original em thickness + soft glow */
    outline: 0.075em solid rgba(255, 213, 79, 0.85);
    outline-offset: 0.04em;
    box-shadow:
      0 0 0 0.075em rgba(255, 213, 79, 0.4),
      0 0 0.45em rgba(255, 213, 79, 0.85),
      0 0 0.9em rgba(255, 213, 79, 0.55),
      0 2px 8px rgba(0, 0, 0, 0.35);
  }
  .mlcad-measure-canvas.mlcad-measure-selected {
    /* font-size is seeded from the paired badge so em tracks text size */
    filter:
      drop-shadow(0 0 0.12em #ffd54f)
      drop-shadow(0 0 0.3em rgba(255, 213, 79, 0.95))
      drop-shadow(0 0 0.6em rgba(255, 213, 79, 0.55));
  }

  #mlcad-markup-overlays {
    position: absolute;
    inset: 0;
    pointer-events: none;
    z-index: var(--mlcad-z-markup);
    overflow: hidden;
  }
  .mlcad-markup-canvas {
    position: absolute;
    left: 0;
    top: 0;
    z-index: 1;
    pointer-events: none;
  }
  .mlcad-markup-badge,
  .mlcad-markup-stamp {
    position: absolute;
    z-index: 2;
    padding: 3px 10px;
    border-radius: 14px;
    background: var(--mlcad-ui-bg-elevated);
    border: 1px solid var(--mlcad-markup-accent-border);
    color: var(--mlcad-markup-accent);
    font-size: 12px;
    font-weight: 600;
    white-space: pre-wrap;
    max-width: 240px;
    min-width: 80px;
    min-height: 1.75em;
    box-sizing: border-box;
    transform: translate(-50%, -50%);
    box-shadow: 0 2px 8px rgba(0, 0, 0, 0.35);
    pointer-events: auto;
    cursor: grab;
    touch-action: none;
    user-select: none;
  }
  .mlcad-markup-stamp {
    border-radius: 4px;
    border-width: 2px;
    text-transform: uppercase;
    letter-spacing: 0.04em;
    font-size: 11px;
    white-space: nowrap;
    min-width: 0;
  }
  .mlcad-markup-preview-dot {
    position: absolute;
    font-size: 12px;
    width: 0.55em;
    height: 0.55em;
    min-width: 5px;
    min-height: 5px;
    border-radius: 50%;
    background: var(--mlcad-markup-accent);
    border: 0.12em solid rgba(255, 255, 255, 0.9);
    box-sizing: border-box;
    transform: translate(-50%, -50%);
    pointer-events: none;
  }
  .mlcad-markup-dot {
    position: absolute;
    z-index: 3;
    font-size: 12px;
    width: 0.55em;
    height: 0.55em;
    min-width: 5px;
    min-height: 5px;
    border-radius: 50%;
    background: var(--mlcad-markup-accent);
    border: 0.12em solid rgba(255, 255, 255, 0.9);
    box-sizing: border-box;
    transform: translate(-50%, -50%);
    visibility: hidden;
    pointer-events: none;
    cursor: grab;
  }
  .mlcad-markup-dot.mlcad-markup-selected {
    visibility: visible;
    pointer-events: auto;
    box-shadow:
      0 0 0 0.06em rgba(255, 213, 79, 0.75),
      0 0 0.35em rgba(255, 213, 79, 0.9),
      0 0 0.7em rgba(255, 213, 79, 0.5);
  }
  #mlcad-markup-overlays.mlcad-grip-dragging .mlcad-markup-dot {
    visibility: hidden !important;
    pointer-events: none !important;
  }
  .mlcad-markup-badge.mlcad-markup-selected,
  .mlcad-markup-stamp.mlcad-markup-selected {
    outline: 0.075em solid rgba(255, 213, 79, 0.85);
    outline-offset: 0.04em;
    box-shadow:
      0 0 0 0.075em rgba(255, 213, 79, 0.4),
      0 0 0.45em rgba(255, 213, 79, 0.85),
      0 0 0.9em rgba(255, 213, 79, 0.55),
      0 2px 8px rgba(0, 0, 0, 0.35);
  }
  .mlcad-markup-canvas.mlcad-markup-selected {
    filter:
      drop-shadow(0 0 0.12em #ffd54f)
      drop-shadow(0 0 0.3em rgba(255, 213, 79, 0.95))
      drop-shadow(0 0 0.6em rgba(255, 213, 79, 0.55));
  }

  #mlcad-loading {
    position: fixed; inset: 0; z-index: 100;
    display: flex; align-items: center; justify-content: center;
    background: #121418;
    transition: opacity 0.35s ease, visibility 0.35s ease;
  }
  #mlcad-loading.mlcad-loading--done {
    opacity: 0; visibility: hidden; pointer-events: none;
  }
  #mlcad-loading.mlcad-loading--gate .mlcad-loading-spinner {
    display: none;
  }
  .mlcad-loading-spinner {
    width: 48px; height: 48px; box-sizing: border-box;
    border: 3px solid rgba(255, 255, 255, 0.12);
    border-top-color: var(--mlcad-accent);
    border-radius: 50%;
    animation: mlcad-spin 0.85s linear infinite;
  }
  @keyframes mlcad-spin { to { transform: rotate(360deg); } }

  #mlcad-access-gate {
    display: flex;
    align-items: center;
    justify-content: center;
    width: 100%;
    max-width: 360px;
    padding: 0 20px;
    box-sizing: border-box;
  }
  #mlcad-access-gate[hidden] {
    display: none !important;
  }
  .mlcad-access-card {
    width: 100%;
    padding: 24px 20px;
    border-radius: 10px;
    border: 1px solid var(--mlcad-ui-border);
    background: var(--mlcad-ui-bg-elevated);
    box-shadow: var(--mlcad-shadow);
    box-sizing: border-box;
  }
  .mlcad-access-title {
    margin: 0 0 8px;
    font-size: 16px;
    font-weight: 600;
    color: var(--mlcad-ui-text);
    text-align: center;
  }
  .mlcad-access-hint {
    margin: 0 0 16px;
    font-size: 13px;
    line-height: 1.45;
    color: var(--mlcad-ui-muted);
    text-align: center;
  }
  .mlcad-access-expiry {
    margin: -8px 0 16px;
    font-size: 12px;
    line-height: 1.4;
    color: var(--mlcad-ui-muted);
    text-align: center;
  }
  .mlcad-access-expiry[hidden] {
    display: none;
  }
  .mlcad-access-expiry.mlcad-expiry-countdown {
    width: fit-content;
    max-width: 100%;
    margin-left: auto;
    margin-right: auto;
    margin-bottom: 16px;
    padding: 6px 10px;
    border-radius: 6px;
    box-sizing: border-box;
  }
  .mlcad-access-field {
    display: flex;
    gap: 8px;
    margin-bottom: 12px;
  }
  .mlcad-access-field input {
    flex: 1 1 auto;
    min-width: 0;
    height: 36px;
    padding: 0 12px;
    border-radius: 6px;
    border: 1px solid var(--mlcad-ui-border);
    background: rgba(0, 0, 0, 0.25);
    color: var(--mlcad-ui-text);
    font: inherit;
    box-sizing: border-box;
  }
  .mlcad-access-field input:focus {
    outline: none;
    border-color: rgba(26, 140, 255, 0.65);
    box-shadow: 0 0 0 2px rgba(26, 140, 255, 0.2);
  }
  .mlcad-access-submit {
    width: 100%;
    height: 36px;
    border: 1px solid rgba(26, 140, 255, 0.55);
    border-radius: 6px;
    background: rgba(26, 140, 255, 0.22);
    color: #fff;
    font: inherit;
    font-weight: 600;
    cursor: pointer;
  }
  .mlcad-access-submit:hover {
    background: rgba(26, 140, 255, 0.32);
  }
  .mlcad-access-error {
    margin: 0;
    font-size: 12px;
    line-height: 1.4;
    color: #ff8a80;
    text-align: center;
  }
  .mlcad-access-error[hidden] {
    display: none;
  }
  .mlcad-access-gate--locked .mlcad-access-submit:disabled,
  .mlcad-access-gate--locked .mlcad-access-field input:disabled {
    opacity: 0.55;
    cursor: not-allowed;
  }
  .mlcad-access-field[hidden],
  .mlcad-access-submit[hidden],
  .mlcad-access-gate--expired .mlcad-access-field,
  .mlcad-access-gate--expired .mlcad-access-submit,
  .mlcad-access-gate--expired #mlcad-access-expiry,
  .mlcad-access-gate--expired #mlcad-access-error {
    display: none !important;
  }
  .mlcad-expiry-badge {
    position: relative;
    flex: 0 0 auto;
    margin-left: auto;
    max-width: none;
    padding: 8px 12px;
    border-radius: 6px;
    border: 1px solid var(--mlcad-ui-border);
    background: var(--mlcad-ui-bg-elevated);
    box-shadow: var(--mlcad-shadow);
    color: var(--mlcad-ui-text);
    font-size: 12px;
    line-height: 1.4;
    white-space: nowrap;
    pointer-events: none;
    box-sizing: border-box;
  }
  .mlcad-expiry-badge[hidden] {
    display: none !important;
  }
  .mlcad-expiry-countdown {
    border-color: rgba(255, 152, 0, 0.55);
    background: rgba(255, 152, 0, 0.16);
    color: #ffcc80;
    font-variant-numeric: tabular-nums;
  }

  @media (max-width: 600px) {
    :root {
      --mlcad-drawer-width: min(280px, calc(100vw - 16px));
      --mlcad-ui-inset: 0px;
      --mlcad-toolbar-phone-height: 56px;
      /* Portrait min width (narrower than simple-ui's height - 4). */
      --mlcad-toolbar-phone-btn-size: max(
        24px,
        calc(var(--mlcad-toolbar-phone-height) - 16px)
      );
    }
    #mlcad-root {
      display: flex;
      flex-direction: column;
    }
    #mlcad-canvas-host {
      position: relative;
      flex: 1 1 auto;
      inset: auto;
      width: 100%;
      min-height: 0;
    }
    #mlcad-sidebar {
      position: relative;
      left: auto;
      top: auto;
      right: auto;
      transform: none;
      width: 100%;
      max-width: none;
      flex: 0 0 auto;
      flex-direction: column-reverse;
      align-items: stretch;
      gap: 0;
      overflow: visible;
    }
    #mlcad-toolbar {
      flex-direction: row;
      width: 100%;
      box-sizing: border-box;
      gap: 0;
      padding: 4px 0;
      border-radius: 0;
      border-left: none;
      border-right: none;
      border-bottom: none;
    }
    #mlcad-toolbar .mlcad-tool-btn {
      flex: 1 1 0;
      width: auto;
      min-width: 0;
      height: auto;
      min-height: var(--mlcad-toolbar-phone-height);
      border-radius: 0;
      padding: 4px 2px;
    }
    #mlcad-toolbar .mlcad-tool-btn-label,
    #mlcad-zoom-strip .mlcad-tool-btn-label,
    #mlcad-measure-strip .mlcad-tool-btn-label,
    #mlcad-markup-strip .mlcad-tool-btn-label,
    #mlcad-settings-strip .mlcad-tool-btn-label,
    #mlcad-locale-strip .mlcad-tool-btn-label,
    #mlcad-snap-strip .mlcad-tool-btn-label {
      display: block;
      max-width: 100%;
      overflow: hidden;
      text-overflow: ellipsis;
      white-space: nowrap;
    }
    /* Drop sticky :focus / touch :hover chrome after closing a strip. */
    #mlcad-toolbar .mlcad-tool-btn:focus,
    #mlcad-toolbar .mlcad-tool-btn:focus-visible {
      outline: none;
    }
    #mlcad-toolbar .mlcad-tool-btn:focus:not(.active):not(.is-menu-open),
    #mlcad-toolbar .mlcad-tool-btn:focus-visible:not(.active):not(.is-menu-open) {
      background: transparent;
      border-color: transparent;
    }
    @media (hover: none) {
      #mlcad-toolbar .mlcad-tool-btn:hover:not(.active):not(.is-menu-open) {
        background: transparent;
        border-color: transparent;
      }
    }
    .mlcad-tool-btn.has-children::after {
      display: none;
    }
    #mlcad-toolbar-toggle,
    #mlcad-toolbar .mlcad-tool-separator {
      display: none !important;
    }
    /* Float above the bottom bar so the wrap does not occupy an in-flow
       rectangle of page background around the rounded strip. */
    #mlcad-sidebar > #mlcad-snap-strip-wrap,
    #mlcad-sidebar > #mlcad-measure-strip-wrap,
    #mlcad-sidebar > #mlcad-markup-strip-wrap,
    #mlcad-sidebar > #mlcad-zoom-strip-wrap,
    #mlcad-sidebar > #mlcad-settings-strip-wrap,
    #mlcad-sidebar > #mlcad-locale-strip-wrap {
      position: absolute;
      left: 0;
      right: 0;
      bottom: 100%;
      width: auto;
      flex-direction: column;
      align-items: stretch;
      background: none;
      box-shadow: none;
      backdrop-filter: none;
      overflow: visible;
      pointer-events: none;
      z-index: calc(var(--mlcad-z-chrome) + 1);
    }
    #mlcad-settings-strip-wrap:not([hidden]) {
      display: flex !important;
    }
    #mlcad-snap-strip,
    #mlcad-measure-strip,
    #mlcad-markup-strip,
    #mlcad-zoom-strip,
    #mlcad-settings-strip,
    #mlcad-locale-strip {
      display: grid;
      /* Fallback before wrap-pack JS: auto-fit stretches a short strip evenly.
         JS then sets an explicit column count so wrapped last rows stay narrow. */
      grid-template-columns: repeat(
        auto-fit,
        minmax(var(--mlcad-toolbar-phone-btn-size), 1fr)
      );
      justify-content: start;
      align-content: flex-start;
      width: auto;
      box-sizing: border-box;
      gap: 0;
      margin: 4px 8px 8px;
      padding: 4px 0;
      border-radius: 8px;
      /* Match active toolbar button outline. */
      border: 1px solid var(--mlcad-tool-btn-active-border);
      box-shadow: none;
      backdrop-filter: none;
      overflow: hidden;
      isolation: isolate;
      clip-path: inset(0 round 8px);
      pointer-events: auto;
    }
    #mlcad-snap-strip .mlcad-tool-btn,
    #mlcad-measure-strip .mlcad-tool-btn,
    #mlcad-markup-strip .mlcad-tool-btn,
    #mlcad-zoom-strip .mlcad-tool-btn,
    #mlcad-settings-strip .mlcad-tool-btn,
    #mlcad-locale-strip .mlcad-tool-btn {
      width: 100%;
      min-width: 0;
      height: auto;
      min-height: var(--mlcad-toolbar-phone-height);
      border-radius: 0;
      padding: 4px 2px;
      box-sizing: border-box;
    }
    #mlcad-measure-strip .mlcad-tool-separator,
    #mlcad-markup-strip .mlcad-tool-separator {
      display: none;
    }
    #mlcad-polar-angles {
      flex-direction: row;
      flex-wrap: wrap;
      max-width: none;
      width: 100%;
      box-sizing: border-box;
      border-radius: 0;
      pointer-events: auto;
    }
    #mlcad-layer-drawer,
    #mlcad-review-drawer,
    #mlcad-measure-drawer {
      position: fixed;
      left: 0;
      right: 0;
      bottom: var(--mlcad-phone-drawer-bottom, var(--mlcad-toolbar-phone-height));
      top: auto;
      margin: 0;
      width: 100%;
      max-width: none;
      height: min(42vh, calc(100vh - var(--mlcad-phone-drawer-bottom, var(--mlcad-toolbar-phone-height)) - 12px));
      max-height: calc(100vh - var(--mlcad-phone-drawer-bottom, var(--mlcad-toolbar-phone-height)) - 12px);
      z-index: calc(var(--mlcad-z-chrome) + 1);
      border-radius: 12px 12px 0 0;
      pointer-events: auto;
    }
    #mlcad-layer-drawer .mlcad-drawer-sheet-chrome,
    #mlcad-review-drawer .mlcad-drawer-sheet-chrome,
    #mlcad-measure-drawer .mlcad-drawer-sheet-chrome {
      display: flex;
      align-items: center;
      flex: 0 0 auto;
      min-height: 28px;
    }
    #mlcad-layer-drawer .mlcad-drawer-header,
    #mlcad-review-drawer .mlcad-drawer-header,
    #mlcad-measure-drawer .mlcad-drawer-header {
      display: none;
    }
    .mlcad-layer-action-btn {
      min-height: 28px;
      padding: 3px 6px;
      font-size: 11px;
      gap: 4px;
    }
    .mlcad-layer-action-btn svg { width: 12px; height: 12px; }
    .mlcad-layer-zoom {
      width: 20px;
      height: 20px;
    }
    .mlcad-layer-zoom svg {
      width: 12px;
      height: 12px;
    }
    #mlcad-top-chrome {
      left: 8px;
      right: 8px;
      top: 8px;
    }

  }

  /* Pad / coarse pointer: same toolbar as desktop, minus select and pan. */
  @media (max-width: 960px), (pointer: coarse) {
    #mlcad-toolbar [data-action="select"],
    #mlcad-toolbar [data-action="pan"] {
      display: none !important;
    }
  }

  /*
   * Hide toolbar chrome during measure / markup without changing canvas size.
   * On phone the sidebar is in the flex column; display:none would expand
   * #mlcad-canvas-host and shift the drawing. Session panel floats on top.
   */
  #mlcad-root.mlcad-session-active #mlcad-sidebar {
    visibility: hidden !important;
    pointer-events: none !important;
  }
`;function ah(e,t=`measure`,n=!0){return`
  <div id="mlcad-loading" aria-hidden="true" style="background:${e}">
    <div class="mlcad-loading-spinner"></div>
    <div id="mlcad-access-gate" hidden>
      <form id="mlcad-access-form" class="mlcad-access-card">
        <h2 class="mlcad-access-title" data-i18n-key="access.title" data-i18n-text>Protected drawing</h2>
        <p class="mlcad-access-hint" data-i18n-key="access.passwordPrompt" data-i18n-text>Enter the password to open this file.</p>
        <p id="mlcad-access-expiry" class="mlcad-access-expiry" hidden></p>
        <div class="mlcad-access-field">
          <input
            id="mlcad-access-password"
            type="password"
            autocomplete="off"
            data-i18n-key="access.passwordPlaceholder"
            data-i18n-attr="placeholder aria-label"
            placeholder="Password"
            aria-label="Password"
          />
        </div>
        <button type="submit" class="mlcad-access-submit" data-i18n-key="access.unlock" data-i18n-text>Unlock</button>
        <p id="mlcad-access-error" class="mlcad-access-error" hidden></p>
      </form>
    </div>
  </div>
  <div id="mlcad-root">
    <div id="mlcad-canvas-host">
      <div id="mlcad-top-chrome">
        <footer id="mlcad-status-bar" aria-live="polite" hidden></footer>
      </div>
    </div>
    <aside id="mlcad-sidebar">
      <nav id="mlcad-toolbar" data-i18n-attr="aria-label" data-i18n-key="toolbar.viewerTools" aria-label="Viewer tools"></nav>
      ${t===`measure`?`<div id="mlcad-polar-angles" role="group" data-i18n-attr="aria-label" data-i18n-key="settings.polarAngles" aria-label="Polar tracking angles" hidden>
          ${rh.map(e=>`<button type="button" class="mlcad-tool-btn mlcad-settings-option-btn mlcad-polar-angle-btn" data-polar-ang="${e}" title="${e}°" aria-label="${e}°"><span class="mlcad-settings-option-indicator" aria-hidden="true"></span><span class="mlcad-settings-option-text">${e}°</span></button>`).join(``)}
        </div><div id="mlcad-measure-drawer" role="dialog" data-i18n-attr="aria-label" data-i18n-key="measurePanel.title" aria-label="Measurements" hidden>
        ${oh(`mlcad-measure-sheet-close`,`measurePanel.close`,`Close measurements`)}
        <div class="mlcad-drawer-header">
          <span data-i18n-key="measurePanel.title" data-i18n-text>Measurements</span>
          <button type="button" class="mlcad-drawer-close" id="mlcad-measure-close" data-i18n-key="measurePanel.close" data-i18n-attr="aria-label" aria-label="Close measurements">×</button>
        </div>
        <div class="mlcad-measure-toolbar">
          <div class="mlcad-measure-filter" role="group" data-i18n-key="measurePanel.filterGroup" data-i18n-attr="aria-label" aria-label="Filter by type">
            <button type="button" class="mlcad-measure-filter-btn" data-measure-filter="distance" aria-pressed="false" data-i18n-key="measurePanel.filterDistance" data-i18n-text data-i18n-attr="title aria-label" title="Distance">Distance</button>
            <button type="button" class="mlcad-measure-filter-btn" data-measure-filter="arc" aria-pressed="false" data-i18n-key="measurePanel.filterArc" data-i18n-text data-i18n-attr="title aria-label" title="Arc">Arc</button>
            <button type="button" class="mlcad-measure-filter-btn" data-measure-filter="radius" aria-pressed="false" data-i18n-key="measurePanel.filterRadius" data-i18n-text data-i18n-attr="title aria-label" title="Radius">Radius</button>
            <button type="button" class="mlcad-measure-filter-btn" data-measure-filter="angle" aria-pressed="false" data-i18n-key="measurePanel.filterAngle" data-i18n-text data-i18n-attr="title aria-label" title="Angle">Angle</button>
            <button type="button" class="mlcad-measure-filter-btn" data-measure-filter="area" aria-pressed="false" data-i18n-key="measurePanel.filterArea" data-i18n-text data-i18n-attr="title aria-label" title="Area">Area</button>
          </div>
          <button type="button" class="mlcad-measure-clear" data-i18n-key="measurePanel.clear" data-i18n-text>Clear all</button>
        </div>
        <div class="mlcad-measure-table-wrap">
          <table class="mlcad-measure-table">
            <thead>
              <tr>
                <th data-measure-col="type" data-i18n-key="measurePanel.type" data-i18n-text>Type</th>
                <th data-measure-col="value" data-i18n-key="measurePanel.value" data-i18n-text>Value</th>
                <th></th>
              </tr>
            </thead>
            <tbody></tbody>
          </table>
        </div>
      </div><div id="mlcad-review-drawer" role="dialog" data-i18n-attr="aria-label" data-i18n-key="review.title" aria-label="Review" hidden>
        ${oh(`mlcad-review-sheet-close`,`review.close`,`Close review`)}
        <div class="mlcad-drawer-header">
          <span data-i18n-key="review.title" data-i18n-text>Review</span>
          <button type="button" class="mlcad-drawer-close" id="mlcad-review-close" data-i18n-key="review.close" data-i18n-attr="aria-label" aria-label="Close review">×</button>
        </div>
        <div class="mlcad-review-toolbar">
          <input type="search" class="mlcad-review-search" data-i18n-key="review.searchPlaceholder" data-i18n-attr="placeholder" placeholder="Search markups" />
          <button type="button" class="mlcad-review-clear" data-i18n-key="review.clear" data-i18n-text>Clear all</button>
        </div>
        <div class="mlcad-review-table-wrap">
          <table class="mlcad-review-table">
            <thead>
              <tr>
                <th data-review-col="type" data-i18n-key="review.type" data-i18n-text>Type</th>
                <th data-review-col="status" data-i18n-key="review.status" data-i18n-text>Status</th>
                <th data-review-col="author" data-i18n-key="review.author" data-i18n-text>Author</th>
                <th data-review-col="summary" data-i18n-key="review.summary" data-i18n-text>Summary</th>
              </tr>
            </thead>
            <tbody></tbody>
          </table>
        </div>
        <div class="mlcad-review-detail" hidden>
          <div class="mlcad-review-detail-header">
            <div class="mlcad-review-detail-title" data-i18n-key="review.details" data-i18n-text>Details</div>
            <button type="button" class="mlcad-review-detail-close" data-i18n-key="review.closeDetails" data-i18n-attr="title aria-label" title="Close details" aria-label="Close details">×</button>
          </div>
          <div class="mlcad-review-field">
            <label class="mlcad-review-field-label" data-review-field="status" data-i18n-key="review.status" data-i18n-text>Status</label>
            <select class="mlcad-review-status"></select>
          </div>
          <div class="mlcad-review-field">
            <label class="mlcad-review-field-label" data-review-field="author" data-i18n-key="review.author" data-i18n-text>Author</label>
            <input type="text" class="mlcad-review-author" disabled />
          </div>
          <div class="mlcad-review-field">
            <label class="mlcad-review-field-label" data-review-field="label" data-i18n-key="review.label" data-i18n-text>Label</label>
            <input type="text" class="mlcad-review-text" />
          </div>
          <div class="mlcad-review-field">
            <label class="mlcad-review-field-label" data-review-field="comment" data-i18n-key="review.comment" data-i18n-text>Comment</label>
            <textarea class="mlcad-review-comment" rows="2"></textarea>
          </div>
          <div class="mlcad-review-detail-actions">
            <button type="button" class="mlcad-review-zoom" data-i18n-key="review.zoomTo" data-i18n-text>Zoom to</button>
            <button type="button" class="mlcad-review-delete" data-i18n-key="review.delete" data-i18n-text>Delete</button>
          </div>
        </div>
      </div>`:``}
      <div id="mlcad-layer-drawer" role="dialog" data-i18n-attr="aria-label" data-i18n-key="layers.title" aria-label="Layers" hidden>
        ${oh(`mlcad-layer-sheet-close`,`layers.close`,`Close layers`)}
        <div class="mlcad-drawer-header">
          <span data-i18n-key="layers.title" data-i18n-text>Layers</span>
          <button type="button" class="mlcad-drawer-close" id="mlcad-layer-close" data-i18n-key="layers.close" data-i18n-attr="aria-label" aria-label="Close layers">×</button>
        </div>
        <div class="mlcad-layer-actions">
          <button type="button" class="mlcad-layer-action-btn" id="mlcad-layer-show-all">
            ${nh.layerOn}<span data-i18n-key="layers.showAll" data-i18n-text>Show all</span>
          </button>
          <button type="button" class="mlcad-layer-action-btn" id="mlcad-layer-hide-all">
            ${nh.layerOff}<span data-i18n-key="layers.hideAll" data-i18n-text>Hide all</span>
          </button>
        </div>
        <div id="mlcad-layer-list"></div>
      </div>
    </aside>
  </div>
`}function oh(e,t,n){return`<div class="mlcad-drawer-sheet-chrome">
          <div class="mlcad-drawer-grabber" role="separator" aria-orientation="horizontal"></div>
          <button type="button" class="mlcad-drawer-sheet-close" id="${e}" data-i18n-key="${t}" data-i18n-attr="aria-label" aria-label="${n}">${nh.chevronDown}</button>
        </div>`}function sh(e,t){let n=t.title??e.meta.title??`CAD Drawing`,r=t.encoded??so(e),i=t.viewerRuntime,a=oo,o=r.compression,s=t.accessManifest?.encrypted===!0,c=`#${e.meta.background.toString(16).padStart(6,`0`)}`,l=lf(e.meta.locale)??`en`,u=e.meta.viewerMode??`measure`,d=e.meta.exportLayouts!==!1,f=t.accessManifest?`  <script id="mlcad-access" type="application/json">${dh(JSON.stringify(t.accessManifest))}<\/script>
`:``,p=s?`${a}+aes-gcm;base85`:`${a}+${o};base85`;return`<!DOCTYPE html>
<html lang="${l}">
<head>
  <meta charset="utf-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1" />
  <meta name="generator" content="mlightcad-cad-html-plugin" />
  <title>${lh(n)}</title>
  <style>${ih}</style>
</head>
<body>
${ah(c,u,d)}
${f}  <script id="mlcad-snapshot" type="${p}">${r.payload}<\/script>
  <script>${uh(i)}<\/script>
</body>
</html>`}function ch(e,t){let n=t.title??e.meta.title??`CAD Drawing`,r=t.viewerRuntime,i=`#${e.meta.background.toString(16).padStart(6,`0`)}`,a=lf(e.meta.locale)??`en`,o=e.meta.viewerMode??`measure`,s=e.meta.exportLayouts!==!1,c=t.manifestUrl?.trim(),l=JSON.stringify(c&&c!==`./drawing.acex.json`?{manifestUrl:c}:{});return`<!DOCTYPE html>
<html lang="${a}">
<head>
  <meta charset="utf-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1" />
  <meta name="generator" content="mlightcad-cad-html-plugin" />
  <title>${lh(n)}</title>
  <style>${ih}</style>
</head>
<body>
${ah(i,o,s)}
  <script id="mlcad-package" type="application/json">${dh(l)}<\/script>
  <script>${uh(r)}<\/script>
</body>
</html>`}function lh(e){return e.replace(/&/g,`&amp;`).replace(/</g,`&lt;`).replace(/>/g,`&gt;`).replace(/"/g,`&quot;`)}function uh(e){return e.replace(/<\/script/gi,`<\\/script`)}function dh(e){return e.replace(/</g,`\\u003c`)}var fh=1,ph=1e5,mh=16,hh=12;function gh(e,t=Date.now(),n){return e===`never`?null:e===`custom`?n??null:t+e*24*60*60*1e3}function _h(e){var t;let n=!!((t=e.password)!=null&&t.trim());return e.expiresAt!=null||n}function eg(e){var t;if(!_h(e))return;let n=!!((t=e.password)!=null&&t.trim());return{v:fh,expiresAt:e.expiresAt,encrypted:n,...n&&e.salt?{salt:e.salt}:{}}}async function tg(e,t){let n=t!=null&&t.trim()?new Uint8Array(sg(t)):crypto.getRandomValues(new Uint8Array(mh));return{key:await ag(e,n),salt:og(n)}}async function ng(e,t){let n=crypto.getRandomValues(new Uint8Array(hh)),r=new Uint8Array(t),i=new Uint8Array(await crypto.subtle.encrypt({name:`AES-GCM`,iv:n},e,r)),a=new Uint8Array(n.length+i.length);return a.set(n,0),a.set(i,n.length),a}async function rg(e,t,n=`base85`){let{key:r,salt:i}=await tg(e);return{encryptedPayload:fi(await ng(r,function(e,t){let n=e.length>0&&(e.charCodeAt(0)<=32||e.charCodeAt(e.length-1)<=32)?e.trim():e;return t===`base85`?mi(n):_i(n)}(t,n)),n),salt:i}}async function ig(e,t){if(!_h(t))return{encoded:e};let n=t.password?.trim();if(n){let{encryptedPayload:r,salt:i}=await rg(n,e.payload);return{encoded:{payload:r,compression:e.compression},manifest:eg({expiresAt:t.expiresAt,password:n,salt:i})}}return{encoded:e,manifest:eg({expiresAt:t.expiresAt})}}async function ag(e,t){let n=new TextEncoder,r=await crypto.subtle.importKey(`raw`,n.encode(e),`PBKDF2`,!1,[`deriveKey`]);return crypto.subtle.deriveKey({name:`PBKDF2`,salt:new Uint8Array(t),iterations:ph,hash:`SHA-256`},r,{name:`AES-GCM`,length:256},!1,[`encrypt`,`decrypt`])}function og(e){let t=``;for(let n=0;n<e.length;n++)t+=String.fromCharCode(e[n]);return btoa(t)}function sg(e){let t=atob(e.trim()),n=new Uint8Array(t.length);for(let e=0;e<t.length;e++)n[e]=t.charCodeAt(e);return n}var cg=256;function lg(e,t=mf){return!(t>0)||ea(e)<=t?[e]:e.indices&&e.indices.length>=2?hg(e,t):mg(e,t)}function ug(e,t=mf){return e.texture||!(t>0)||ta(e)<=t?[e]:e.points?function(e,t){return e.indices&&e.indices.length>0?_g(e,t):e_(e,t)}(e,t):!e.indices||e.indices.length<3?e_(e,t):t_(e,t)}function dg(e){return e.linePattern?64+e.linePattern.pattern.length*8:0}function fg(e){return(e.hatchPattern?128:0)+(e.gradientFill?64:0)}function pg(e,t,n){let r=e-cg-t;return r<n?1:Math.max(1,Math.floor(r/n))}function mg(e,t){let n=(e.lineDistances?.length??0)>=2,r=24+(n?8:0),i=pg(t,dg(e),r),a=e.positions.length/6|0;if(a<=1)return[e];let o=[];for(let t=0;t<a;t+=i){let r=Math.min(i,a-t),s=t*6,c={layer:e.layer,color:e.color,offset:e.offset,positions:e.positions.slice(s,s+r*6)};if(a_(e,c),n&&e.lineDistances){let n=t*2;c.lineDistances=e.lineDistances.slice(n,n+r*2)}o.push(c)}return o.length>0?o:[e]}function hg(e,t){let n=e.indices,r=32+((e.lineDistances?.length??0)>0?8:0),i=pg(t,dg(e),r),a=[];for(let t=0;t+1<n.length;){let r=Math.min(i*2,n.length-t),o=r-r%2;if(o<2)break;a.push(gg(e,t,o)),t+=o}return a.length>0?a:[e]}function gg(e,t,n){let r=i_(e.positions,e.indices.subarray(t,t+n),e.lineDistances?[e.lineDistances]:[],[1]),i={layer:e.layer,color:e.color,offset:e.offset,positions:r.positions,indices:r.indices};return a_(e,i),r.attributes[0]&&r.attributes[0].length>0&&(i.lineDistances=r.attributes[0]),i}function _g(e,t){let n=e.indices,r=16+(e.uvs?8:0)+(e.gradientPositions?8:0),i=pg(t,fg(e),r),a=[];for(let t=0;t<n.length;){let r=Math.min(i,n.length-t);if(r<1)break;a.push(r_(e,t,r)),t+=r}return a.length>0?a:[e]}function e_(e,t){let n=e.positions.length/3|0;if(n<=1)return[e];let r=12+(e.uvs?8:0)+(e.gradientPositions?8:0),i=pg(t,fg(e),r),a=e.points?1:3,o=Math.max(a,i-i%a),s=[];for(let t=0;t<n;t+=o){let r=Math.min(o,n-t),i=r-r%a;if(i<a)break;s.push(n_(e,t,i))}return s.length>0?s:[e]}function t_(e,t){let n=e.indices,r=48+(e.uvs?24:0)+(e.gradientPositions?24:0),i=pg(t,fg(e),r),a=[];for(let t=0;t+2<n.length;){let r=Math.min(i*3,n.length-t),o=r-r%3;if(o<3)break;a.push(r_(e,t,o)),t+=o}return a.length>0?a:[e]}function n_(e,t,n){let r=t*3,i={layer:e.layer,color:e.color,offset:e.offset,positions:e.positions.slice(r,r+n*3)};return o_(e,i),e.uvs&&(i.uvs=e.uvs.slice(t*2,(t+n)*2)),e.gradientPositions&&(i.gradientPositions=e.gradientPositions.slice(t*2,(t+n)*2)),i}function r_(e,t,n){let r=[],i=[];e.uvs&&(r.push(e.uvs),i.push(2)),e.gradientPositions&&(r.push(e.gradientPositions),i.push(2));let a=i_(e.positions,e.indices.subarray(t,t+n),r,i),o={layer:e.layer,color:e.color,offset:e.offset,positions:a.positions,indices:a.indices};o_(e,o);let s=0;return e.uvs&&(o.uvs=a.attributes[s++]),e.gradientPositions&&(o.gradientPositions=a.attributes[s]),o}function i_(e,t,n,r){let i=new Map,a=[],o=new Uint32Array(t.length),s=n.map(()=>[]);for(let c=0;c<t.length;c++){let l=t[c],u=i.get(l);if(u==null){u=i.size,i.set(l,u);let t=l*3;a.push(e[t]??0,e[t+1]??0,e[t+2]??0);for(let e=0;e<n.length;e++){let t=r[e],i=n[e],a=l*t;for(let n=0;n<t;n++)s[e].push(i[a+n]??0)}}o[c]=u}return{positions:Float32Array.from(a),indices:o,attributes:s.map(e=>Float32Array.from(e))}}function a_(e,t){e.linePattern&&(t.linePattern=e.linePattern),e.lineWidth!=null&&(t.lineWidth=e.lineWidth),e.renderOrder!=null&&(t.renderOrder=e.renderOrder),e.excludeFromOsnap&&(t.excludeFromOsnap=!0)}function o_(e,t){e.hatchPattern&&(t.hatchPattern=e.hatchPattern),e.gradientFill&&(t.gradientFill=e.gradientFill),e.side!=null&&(t.side=e.side),e.renderOrder!=null&&(t.renderOrder=e.renderOrder),e.points&&(t.points=!0)}function s_(e,t,n=mf){let r=[],i={lineBatches:[],meshBatches:[],estimatedBytes:64},a=()=>{i.lineBatches.length===0&&i.meshBatches.length===0&&r.length>0||(r.push(i),i={lineBatches:[],meshBatches:[],estimatedBytes:64})},o=e=>{let n=ea(e);i.estimatedBytes+n>t&&(i.lineBatches.length>0||i.meshBatches.length>0)&&a(),i.lineBatches.push(e),i.estimatedBytes+=n},s=e=>{let n=ta(e);i.estimatedBytes+n>t&&(i.lineBatches.length>0||i.meshBatches.length>0)&&a(),i.meshBatches.push(e),i.estimatedBytes+=n},c=Math.min(t,n);for(let t of e.lineBatches)for(let e of lg(t,c))o(e);for(let t of e.meshBatches)for(let e of ug(t,c))s(e);return(r.length===0||i.lineBatches.length>0||i.meshBatches.length>0)&&a(),r.length===0&&r.push({lineBatches:[],meshBatches:[],estimatedBytes:64}),r}function c_(e,t){if(e.version!==4)throw Error(`Unsupported snapshot version: ${e.version}`);let n=t.maxChunkBytes??2097152,r=t.maxBatchBytes??2097152,i=t.maxOsnapChunkBytes??n,a=t.compressChunks!==!1,o=a?`acex.gz`:`acex`,s=a?`osnap.gz`:`osnap`,c=gf,l=function(e,t){let n=e.find(e=>e.btrId===t),r=e.filter(e=>e.btrId!==t);return n?[n,...r]:[...e]}(e.layouts,e.activeLayoutBtrId),u=[],d=[],f=new Map;return l.forEach((e,t)=>{f.set(e.btrId,t);let a=s_(e,n,r),c=[];a.forEach((n,r)=>{let i=`L${t}-${String(r).padStart(3,`0`)}`,a=`chunks/${i}.${o}`;c.push(i),u.push({kind:`geometry`,id:i,href:a,layoutBtrId:e.btrId,lineBatchCount:n.lineBatches.length,meshBatchCount:n.meshBatches.length,chunk:{version:4,layoutBtrId:e.btrId,lineBatches:n.lineBatches,meshBatches:n.meshBatches}})});let l={btrId:e.btrId,name:e.name,isModelSpace:e.isModelSpace,viewports:e.viewports,...e.savedView?{savedView:e.savedView}:{},...e.fitExtents?{fitExtents:e.fitExtents}:{},chunkIds:c},p=e.osnap?.primitives;if(p&&p.length>0){let n=pa(p,i),r=[];n.forEach((n,i)=>{let a=`L${t}-osnap-${String(i).padStart(3,`0`)}`,o=`chunks/${a}.${s}`;r.push(a),u.push({kind:`osnap`,id:a,href:o,layoutBtrId:e.btrId,primitiveCount:n.length,primitives:n})}),l.osnapChunkIds=r}d.push(l)}),{jobs:u,layoutRefs:d,layoutIndexByBtrId:f,manifestFileName:c,compressChunks:a}}function l_(e,t,n,r,i){let a=[],o=[],s=[];for(let e of i){let{job:t,uncompressedByteLength:n,compressed:r}=e;s.push({path:t.href,bytes:r}),t.kind===`geometry`?a.push({id:t.id,href:t.href,layoutBtrId:t.layoutBtrId,byteLength:n,compressedByteLength:r.byteLength,lineBatchCount:t.lineBatchCount,meshBatchCount:t.meshBatchCount}):o.push({id:t.id,href:t.href,layoutBtrId:t.layoutBtrId,byteLength:n,compressedByteLength:r.byteLength,primitiveCount:t.primitiveCount})}let c=e.layouts.map(e=>t[n.get(e.btrId)]),l=new Set(c.find(t=>t.btrId===e.activeLayoutBtrId)?.chunkIds??[]),u=[...a.filter(e=>l.has(e.id)),...a.filter(e=>!l.has(e.id))],d=new Set(c.find(t=>t.btrId===e.activeLayoutBtrId)?.osnapChunkIds??[]),f=[...o.filter(e=>d.has(e.id)),...o.filter(e=>!d.has(e.id))],p={format:`acex-package`,packageVersion:1,snapshotVersion:4,meta:e.meta,layers:e.layers,activeLayoutBtrId:e.activeLayoutBtrId,layouts:c,chunks:u,...f.length>0?{osnapChunks:f}:{}},m=`${JSON.stringify(p)}
`;return s.unshift({path:r,bytes:ti(m)}),{manifest:p,manifestFileName:r,files:s}}async function u_(e,t){if(e.kind===`geometry`){if(!t){let t=df(e.chunk);return{job:e,uncompressedByteLength:t.byteLength,compressed:t}}let{uncompressed:n,compressed:r}=await ff(e.chunk);return{job:e,uncompressedByteLength:n.byteLength,compressed:r}}if(!t){let t=ma({primitives:e.primitives});return{job:e,uncompressedByteLength:t.byteLength,compressed:t}}let{uncompressed:n,compressed:r}=await ha({primitives:e.primitives});return{job:e,uncompressedByteLength:n.byteLength,compressed:r}}async function d_(e,t={}){let{jobs:n,layoutRefs:r,layoutIndexByBtrId:i,manifestFileName:a,compressChunks:o}=c_(e,t);return l_(e,r,i,a,await Promise.all(n.map(e=>u_(e,o))))}async function f_(e,t){let n=await d_(e,t),r=ch(e,{title:e.meta.title,viewerRuntime:t.viewerRuntime,...t.manifestUrl?{manifestUrl:t.manifestUrl}:{}});return{html:r,manifest:n.manifest,manifestFileName:n.manifestFileName,files:[{path:`viewer.html`,bytes:ti(r)},...n.files]}}var p_=`application/vnd.mlightcad.acex-chunk+aes-gcm;base85`,m_=`data-acex-href`;function h_(e){let t=0;for(let n of e.layouts){for(let e of n.lineBatches)t+=ea(e);for(let e of n.meshBatches)t+=ta(e);let e=n.osnap?.primitives;if(e)for(let n of e)t+=fa(n)}return t}function g_(e,t=hf){return h_(e)>=t}async function __(e,t){let n=t.title??e.meta.title??`CAD Drawing`,r=t.viewerRuntime,i=`#${e.meta.background.toString(16).padStart(6,`0`)}`,a=lf(e.meta.locale)??`en`,o=e.meta.viewerMode??`measure`,s=e.meta.exportLayouts!==!1,c=t.expiresAt??null,l=t.password?.trim()||void 0,u=await d_(e,{maxChunkBytes:t.maxChunkBytes??0xc00000,maxBatchBytes:t.maxBatchBytes??t.maxChunkBytes??0xc00000,maxOsnapChunkBytes:t.maxOsnapChunkBytes??2097152}),d,f,p;if(l){let{key:e,salt:t}=await tg(l);d=eg({expiresAt:c,password:l,salt:t}),f={mode:`embedded`,encrypted:!0,encryptedManifest:function(e){return og(e)}(await ng(e,new TextEncoder().encode(`${JSON.stringify(u.manifest)}
`)))},p=await t1(u.files,e)}else d=eg({expiresAt:c}),f={mode:`embedded`,manifest:u.manifest},p=e1(u.files);let m=d?`  <script id="mlcad-access" type="application/json">${i1(JSON.stringify(d))}<\/script>
`:``;return`<!DOCTYPE html>
<html lang="${a}">
<head>
  <meta charset="utf-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1" />
  <meta name="generator" content="mlightcad-cad-html-plugin" />
  <title>${n1(n)}</title>
  <style>${ih}</style>
</head>
<body>
${ah(i,o,s)}
${m}  <script id="mlcad-package" type="application/json">${i1(JSON.stringify(f))}<\/script>
${p}  <script>${r.replace(/<\/script/gi,`<\\/script`)}<\/script>
</body>
</html>`}function e1(e){let t=[];for(let n of e)n.path!==`drawing.acex.json`&&t.push(`  <script type="application/vnd.mlightcad.acex-chunk;base85" data-acex-href="${r1(n.path)}">${fi(n.bytes,`base85`)}<\/script>
`);return t.join(``)}async function t1(e,t){let n=[];for(let r of e){if(r.path===`drawing.acex.json`)continue;let e=await ng(t,r.bytes);n.push(`  <script type="${p_}" ${m_}="${r1(r.path)}">${fi(e,`base85`)}<\/script>
`)}return n.join(``)}function n1(e){return e.replace(/&/g,`&amp;`).replace(/</g,`&lt;`).replace(/>/g,`&gt;`).replace(/"/g,`&quot;`)}function r1(e){return n1(e).replace(/'/g,`&#39;`)}function i1(e){return e.replace(/</g,`\\u003c`)}function a1(e){return!e||e.startsWith(`/`)||e.includes(`\\`)||e.includes(`\0`)?!1:e.split(`/`).every(e=>e.length>0&&e!==`.`&&e!==`..`&&/^[A-Za-z0-9._-]+$/.test(e))}function o1(e){return e.endsWith(`.gz`)}function s1(e){let t={};for(let n of e.files){if(!a1(n.path))throw Error(`Unsafe package path: ${n.path}`);o1(n.path)?t[n.path]=[n.bytes,{level:0}]:t[n.path]=[n.bytes,{level:6}]}return ai(t)}var c1=0xffffff;function l1(e){return e===`white`||e===`space`?e:`black`}function u1(e,t,n){return e===`space`?t?0:c1:n>>>0}function d1(e){let t=e>>>0,n=t>>16&255,r=t>>8&255,i=t&255;return(n*299+r*587+i*114)/1e3>=128}function f1(e){return function(e){let t=e>>>0,n=t>>16&255,r=t>>8&255,i=t&255,a=Math.max(n,r,i),o=Math.min(n,r,i);return a-o>16?null:a<=40?c1:o>=215?0:null}(e)??e}function p1(e,t,n){if(d1(t)!==d1(n)){for(let t of e.lineBatches)t.color=f1(t.color);for(let t of e.meshBatches){if(t.texture)continue;t.color=f1(t.color);let e=t.gradientFill;e&&(e.startColor=f1(e.startColor),e.endColor=f1(e.endColor))}}}function m1(e,t,n){let r=n>>>0;e.meta.background=r;for(let n of e.layouts)p1(n,t,r)}function h1(e,t,n){let r=l1(n);if(e.meta.backgroundMode=r,r===`space`){for(let n of e.layouts)p1(n,t,u1(`space`,n.isModelSpace,0));let n=e.layouts.find(t=>t.btrId===e.activeLayoutBtrId);e.meta.background=u1(`space`,n==null||n.isModelSpace,0)}else m1(e,t,r===`white`?c1:0),e.meta.backgroundMode=r}var g1=`https://mlightcad.com/cad-viewer/docs/`,_1=n0(g1);function e0(){return _1}function t0(e){_1=n0(e)}function n0(e){let t=e.trim();return t?t.replace(/\/+$/,``):g1.replace(/\/+$/,``)}function r0(e,t,n){if(t.length<3)return;let r=n[0],i=n[1];for(let n=0;n+2<t.length;n+=3){let a=uo(t[n],r),o=uo(t[n+1],i);e.valid?(a<e.minX&&(e.minX=a),a>e.maxX&&(e.maxX=a),o<e.minY&&(e.minY=o),o>e.maxY&&(e.maxY=o)):(e.minX=e.maxX=a,e.minY=e.maxY=o,e.valid=!0)}}function i0(e,t){r0(e,t.positions,t.offset)}function a0(e,t){let n={minX:0,minY:0,maxX:0,maxY:0,valid:!1};for(let t of e)i0(n,t);for(let e of t)i0(n,e);return n.valid?{minX:n.minX,minY:n.minY,maxX:n.maxX,maxY:n.maxY}:null}function o0(e,t){return e?t?{minX:Math.min(e.minX,t.minX),minY:Math.min(e.minY,t.minY),maxX:Math.max(e.maxX,t.maxX),maxY:Math.max(e.maxY,t.maxY)}:e:t??null}function s0(e){if(!e||e.length===0)return null;let t=null;for(let n of e)t=o0(t,n.paper);return t}function c0(e){return o0(a0(e.lineBatches,e.meshBatches),s0(e.viewports))}function l0(e,t,n){if(n)return;let r=f0(e,t);if(!(r!=null&&r.newIterator))return;let i=[];for(let e of r.newIterator()){if(!(e instanceof C)||E.isDefaultPaperSpaceViewport(e)||typeof e.toGiViewport!=`function`)continue;let t=e.toGiViewport(),n=t.box,r=t.viewBox,a=d0(n),o=d0(r);if(!a||!o)continue;let s=Number.isFinite(t.viewTwistAngle)?t.viewTwistAngle:e.viewTwistAngle,c=u0(t,e),l={paper:a,model:o};Number.isFinite(s)&&Math.abs(s)>1e-12&&(l.twist=s),c.length>0&&(l.frozenLayers=c),i.push(l)}return i.length>0?i:void 0}function u0(e,t){let n=e.frozenLayers;if(n&&n.length>0)return[...n];let r=t.frozenLayerIds;if(!(r!=null&&r.length))return[];let i=t.database?.tables.layerTable;if(!i)return[];let a=[];for(let e of r){let t=i.getIdAt(e);t&&a.push(t.name)}return a}function d0(e){if(typeof e.isEmpty==`function`&&e.isEmpty())return;let t=e.min.x,n=e.min.y,r=e.max.x,i=e.max.y;if(!(!Number.isFinite(t)||!Number.isFinite(n)||!Number.isFinite(r)||!Number.isFinite(i)||r-t<=0||i-n<=0))return{minX:t,minY:n,maxX:r,maxY:i}}function f0(e,t){let n=e.tables?.blockTable;if(!n)return;let r=typeof n.getIdAt==`function`?n.getIdAt(t):void 0;if(r)return r;if(typeof n.newIterator==`function`){for(let e of n.newIterator())if(e.objectId===t)return e}let i=n.modelSpace;if(i?.objectId===t)return i}var p0=16/9;function m0(e,t,n,r=p0){var i;let a=Number.isFinite(r)&&r>0?r:p0;if(n)return h0(((i=e.tables?.viewportTable)?.getActiveVportBox)?.call(i,a));let o=e.objects?.layout;if(o!=null&&o.newIterator){for(let e of o.newIterator())if(e.blockTableRecordId===t)return h0(e.limits)}}function h0(e){if(!e||typeof e.isEmpty==`function`&&e.isEmpty())return;let t=e.min.x,n=e.min.y,r=e.max.x,i=e.max.y;if(!(!Number.isFinite(t)||!Number.isFinite(n)||!Number.isFinite(r)||!Number.isFinite(i)||r-t<=0||i-n<=0))return{minX:t,minY:n,maxX:r,maxY:i}}function g0(e){let t=e.objects?.layout;if(!(t!=null&&t.newIterator))return[];let n=[];for(let e of t.newIterator()){let t=e.blockTableRecordId;t&&n.push({name:e.layoutName||t,tabOrder:e.tabOrder??0,blockTableRecordId:t})}return n.sort((e,t)=>e.tabOrder-t.tabOrder),n}function _0(e,t,n={}){return tv(e,t,n)}async function ev(e,t,n={}){let r=n.yieldBetweenLayouts;r&&await r();let i=n.exportInvisibleLayers!==!1,a=n.exportLayouts!==!1,o=i?void 0:e=>iv(t,e,i),s=eu(e,{title:n.title,background:n.background}),c=nv(t,i),l=g0(e),u=new Map(l.map(e=>[e.blockTableRecordId,e.name])),d=ov(t,a),f=av(t,l,a),p=[];for(let i of f)p.push(sv(e,t,i,u,n,o)),r&&await r();return{version:4,meta:rv(s,n,p,d),layers:c,layouts:p,activeLayoutBtrId:d}}function tv(e,t,n){let r=n.exportInvisibleLayers!==!1,i=n.exportLayouts!==!1,a=r?void 0:e=>iv(t,e,r),o=eu(e,{title:n.title,background:n.background}),s=nv(t,r),c=g0(e),l=new Map(c.map(e=>[e.blockTableRecordId,e.name])),u=ov(t,i),d=av(t,c,i),f=[];for(let r of d)f.push(sv(e,t,r,l,n,a));return{version:4,meta:rv(o,n,f,u),layers:s,layouts:f,activeLayoutBtrId:u}}function nv(e,t){let n=[];for(let r of e.layers)iv(e,r.name,t)&&n.push({name:r.name,color:r.color,visible:r.visible});return n}function rv(e,t,n,r){let i=n.find(e=>e.btrId===r)??n[0],a=i?c0(i):null,o=t.initialView??`fit`;return{title:e.title,createdAt:new Date().toISOString(),extents:e.extents,viewExtents:a??void 0,units:e.units,grip:e.grip,background:e.background,locale:t.locale??`en`,initialView:o,viewState:o===`current`?t.viewState:void 0,viewerMode:t.viewerMode??`measure`,exportLayouts:t.exportLayouts!==!1,docsBaseUrl:t.docsBaseUrl??e0()}}function iv(e,t,n){if(n)return!0;let r=e.layers.find(e=>e.name===t);return!r||r.visible}function av(e,t,n){if(!n){let t=e.layouts.find(t=>t.btrId===e.modelSpaceBtrId);return t?[t]:[]}let r=new Map(e.layouts.map(e=>[e.btrId,e])),i=new Set,a=[];for(let n of t){if(i.has(n.blockTableRecordId))continue;i.add(n.blockTableRecordId);let t=r.get(n.blockTableRecordId);a.push(t??{btrId:n.blockTableRecordId,name:n.name,isModelSpace:n.blockTableRecordId===e.modelSpaceBtrId,layers:[]})}for(let t of e.layouts)i.has(t.btrId)||(i.add(t.btrId),a.push(t));return a}function ov(e,t){return t&&e.activeLayoutBtrId||e.modelSpaceBtrId}function sv(e,t,n,r,i,a){let o=[],s=[];for(let e of n.layers){if(a&&!a(e.name))continue;let t=ml(e.root);o.push(...t.lineBatches),s.push(...t.meshBatches)}let c=n.isModelSpace||n.btrId===t.modelSpaceBtrId,l=m0(e,n.btrId,c,i.canvasAspectRatio),u=l0(e,n.btrId,c),d=c0({lineBatches:o,meshBatches:s,viewports:u})??void 0,f;if((i.viewerMode??`measure`)===`measure`){let t=performance.now();f=of(e,n.btrId,{includeLayer:a}),console.log(`[chtml] osnap catalog ${r.get(n.btrId)??n.name??n.btrId}: ${(performance.now()-t).toFixed(0)} ms (${f?.primitives.length??0} primitives)`)}return{btrId:n.btrId,name:r.get(n.btrId)??n.name??cv(e,n.btrId),isModelSpace:c,lineBatches:o,meshBatches:s,osnap:f,viewports:u,...l?{savedView:l}:{},...d?{fitExtents:d}:{}}}function cv(e,t){let n=e.tables?.blockTable;if(n!=null&&n.newIterator){for(let e of n.newIterator())if(e.objectId===t)return e.name}return t}var lv=e({AcApHtmlConvertor:()=>ay,createHtmlPlugin:()=>ly,getHtmlPluginOptions:()=>ey,resolveAcApHtmlExportOptions:()=>Q}),uv=400;function dv(e){return Math.floor(e)*1024*1024}function fv(e){return Math.max(1,Math.round(e/1048576))}function pv(e){return Number.isFinite(e)?Math.min(64,Math.max(1,Math.floor(e))):10}function Q(e={}){let t=e.exportFormat===`multi`?`multi`:`single`,n=t===`multi`?dv(pv(e.maxChunkBytes==null?10:fv(e.maxChunkBytes))):pf;return{exportFormat:t,exportInvisibleLayers:e.exportInvisibleLayers!==!1,exportLayouts:e.exportLayouts!==!1,background:l1(e.background),initialView:e.initialView??`fit`,viewerMode:e.viewerMode??`measure`,expiryDays:t===`multi`?`never`:e.expiryDays??`never`,expiresAt:t===`multi`?null:e.expiresAt??null,password:t===`multi`?``:e.password?.trim()??``,maxChunkBytes:n,compressChunks:t!==`multi`||e.compressChunks!==!1}}function mv(e){let t=e.maxChunkBytes??dv(10);return{maxChunkBytes:t,maxBatchBytes:t,maxOsnapChunkBytes:t,compressChunks:e.compressChunks!==!1}}function hv(e){let t=e.activeLayoutView,n=t.center,r=t.trCamera.zoom,i=Math.max(t.height,1),a=2*uv*r/i;return{centerX:n.x,centerY:n.y,zoom:a}}var gv=`./viewer-runtime.iife.js`,_v={};function ey(){return{..._v}}function ty(e){return e==null?_v.viewerRuntimeUrl==null?gv:String(_v.viewerRuntimeUrl):String(e)}var ny=class{build(e,t,n={}){return _0(t,iy(e),ry(n))}async buildAsync(e,t,n={}){return ev(t,iy(e),{...ry(n),yieldBetweenLayouts:()=>R()})}};function ry(e){return{title:e.title,background:e.background,locale:e.locale??x.currentLocale,exportInvisibleLayers:e.exportInvisibleLayers,exportLayouts:e.exportLayouts,initialView:e.initialView,viewState:e.viewState,viewerMode:e.viewerMode,canvasAspectRatio:e.canvasAspectRatio,docsBaseUrl:function(){try{t0(a())}catch{}return e0()}()}}function iy(e){return{layers:[...e.layers.values()].map(e=>({name:e.name,color:e.color.RGB??0xffffff,visible:!e.isOff&&!e.isFrozen})),layouts:[...e.layouts.entries()].map(([t,n])=>({btrId:t,isModelSpace:t===e.modelSpaceBtrId,layers:[...n.layers.values()].map(e=>({name:e.name,root:e.internalObject}))})),activeLayoutBtrId:e.activeLayoutBtrId||e.modelSpaceBtrId,modelSpaceBtrId:e.modelSpaceBtrId}}function $(e,t){console.log(`[chtml] ${e}: ${t.toFixed(0)} ms`)}var ay=class{constructor(e={}){this.options=e,this._snapshotBuilder=new ny}async prepareAcTrView2dForHtmlExport(e,n={}){if(!e||!(`cadScene`in e)||!e.cadScene)throw Error(`CAD scene is not available. Open a drawing before exporting to HTML.`);if(!(e instanceof t))throw Error(`HTML export requires a 2D CAD view. Open a drawing before exporting.`);let r=Q(n),i={includeInvisibleLayers:r.exportInvisibleLayers,includeLayouts:r.exportLayouts};return await e.ensureEntitiesConvertedForExport(i),await R(),e}async convert(e,t={},n){let r=o.instance,i=Q(t),a=performance.now();await r.withBusyIndicator(async()=>{await R();let t=r.curDocument,o=performance.now(),s=await this.prepareAcTrView2dForHtmlExport(n??r.curView,i);$(`prepare (missing entities)`,performance.now()-o);let c=e||t.fileName||t.docTitle,l=lt(c);o=performance.now();let u=await this._snapshotBuilder.buildAsync(s.cadScene,t.database,{title:l,background:s.backgroundColor,exportInvisibleLayers:i.exportInvisibleLayers,exportLayouts:i.exportLayouts,initialView:i.initialView,viewerMode:i.viewerMode,viewState:i.initialView===`current`&&(i.exportLayouts||s.activeLayoutBtrId===s.modelSpaceBtrId)?hv(s):void 0,canvasAspectRatio:s.width/Math.max(s.height,1)});h1(u,s.backgroundColor,i.background),$(`snapshot build`,performance.now()-o),await R(),o=performance.now();let d=await this.loadViewerRuntime();if($(`load viewer runtime`,performance.now()-o),await R(),i.exportFormat===`multi`){o=performance.now();let e=mv(i),t=await f_(u,{viewerRuntime:d,baseName:l,...e});$(e.compressChunks?`package + gzip chunks`:`package chunks`,performance.now()-o),o=performance.now();let n=s1(t);$(`zip package`,performance.now()-o),await R(),this.downloadBytes(n,pe(c,`zip`),`application/zip`),$(`chtml total`,performance.now()-a);return}let f=gh(i.expiryDays,Date.now(),i.expiresAt);o=performance.now();let p=await this.packSelfContainedHtml(u,d,{expiresAt:f,password:i.password||void 0});$(`pack self-contained html`,performance.now()-o),await R(),this.downloadHtml(p,pe(c,`html`)),$(`chtml total`,performance.now()-a)})}async packSnapshot(e,t){await o.instance.withBusyIndicator(async()=>{await R();let n=await this.loadViewerRuntime();await R();let r=await this.packSelfContainedHtml(e,n,{expiresAt:null});await R(),this.downloadHtml(r,t)})}async packSelfContainedHtml(e,t,n){if(g_(e))return __(e,{title:e.meta.title,viewerRuntime:t,expiresAt:n.expiresAt,password:n.password});let r=await ig(so(e),{expiresAt:n.expiresAt,password:n.password});return sh(e,{title:e.meta.title,viewerRuntime:t,encoded:r.encoded,accessManifest:r.manifest})}async loadViewerRuntime(){let e=ty(this.options.viewerRuntimeUrl),t=await fetch(e);if(!t.ok)throw Error(`Failed to load HTML viewer runtime from "${e}" (${t.status}). Install @mlightcad/cad-html-plugin, copy viewer-runtime.iife.js to your app assets, and set viewerRuntimeUrl on registerLazyHtmlPlugin / createHtmlPlugin / AcApHtmlConvertor.`);return t.text()}downloadHtml(e,t){this.downloadBytes(new TextEncoder().encode(e),t,`text/html;charset=utf-8`)}downloadBytes(e,t,n){let r=new Uint8Array(e.byteLength);r.set(e);let i=new Blob([r],{type:n}),a=URL.createObjectURL(i),o=document.createElement(`a`);o.href=a,o.download=t,document.body.appendChild(o),o.click(),document.body.removeChild(o),window.setTimeout(()=>URL.revokeObjectURL(a),6e4)}},oy=class extends st{constructor(e={}){super(),this.pluginOptions=e}async execute(e){let t=await this.promptOptions();t&&await new ay(this.pluginOptions).convert(e.doc.fileName||e.doc.docTitle,t,e.view)}async promptOptions(){let e=Q(),t=await this.promptExportFormat();if(t===void 0)return;let n=await this.promptYesNo(`jig.chtml.exportInvisibleLayers`,e.exportInvisibleLayers);if(n===void 0)return;let r=await this.promptYesNo(`jig.chtml.exportLayouts`,e.exportLayouts);if(r===void 0)return;let i=await this.promptBackground();if(i===void 0)return;let a=await this.promptInitialView();if(a===void 0)return;let o=await this.promptViewerMode(),s,c;if(o!==void 0&&(t!==`multi`||(s=await this.promptChunkSizeMiB())!==void 0&&(c=await this.promptYesNo(`jig.chtml.compressChunks`,e.compressChunks))!==void 0))return Q({exportFormat:t,exportInvisibleLayers:n,exportLayouts:r,background:i,initialView:a,viewerMode:o,...t===`multi`?{maxChunkBytes:s,compressChunks:c}:{}})}async promptExportFormat(){let e=Q(),t=new f(x.t(`jig.chtml.exportFormat`));t.allowNone=!0;let n=t.keywords.add(x.t(`jig.chtml.keywords.single.display`),x.t(`jig.chtml.keywords.single.global`),x.t(`jig.chtml.keywords.single.local`)),r=t.keywords.add(x.t(`jig.chtml.keywords.multi.display`),x.t(`jig.chtml.keywords.multi.global`),x.t(`jig.chtml.keywords.multi.local`));t.keywords.default=e.exportFormat===`multi`?r:n;let i=await o.instance.editor.getKeywords(t);if(i.status!==L.Cancel){if(i.status===L.None)return e.exportFormat;if(i.status===L.OK||i.status===L.Keyword)return i.stringResult?i.stringResult===`Multi`?`multi`:`single`:e.exportFormat}}async promptYesNo(e,t){let n=new f(x.t(e));n.allowNone=!0;let r=n.keywords.add(x.t(`jig.chtml.keywords.yes.display`),x.t(`jig.chtml.keywords.yes.global`),x.t(`jig.chtml.keywords.yes.local`)),i=n.keywords.add(x.t(`jig.chtml.keywords.no.display`),x.t(`jig.chtml.keywords.no.global`),x.t(`jig.chtml.keywords.no.local`));n.keywords.default=t?r:i;let a=await o.instance.editor.getKeywords(n);if(a.status!==L.Cancel){if(a.status===L.None)return t;if(a.status===L.OK||a.status===L.Keyword)return a.stringResult?a.stringResult===`Yes`:t}}async promptChunkSizeMiB(){let e=fv(Q({exportFormat:`multi`}).maxChunkBytes),t=new M(x.t(`jig.chtml.chunkSizeMiB`),1,64);t.allowNone=!0,t.allowZero=!1,t.allowNegative=!1,t.useDefaultValue=!0,t.defaultValue=e;let n=await o.instance.editor.getInteger(t);if(n.status!==L.Cancel){if(n.status===L.None)return dv(e);if(n.status===L.OK)return dv(pv(n.value??e))}}async promptBackground(){let e=Q(),t=new f(x.t(`jig.chtml.background`));t.allowNone=!0;let n=t.keywords.add(x.t(`jig.chtml.keywords.black.display`),x.t(`jig.chtml.keywords.black.global`),x.t(`jig.chtml.keywords.black.local`)),r=t.keywords.add(x.t(`jig.chtml.keywords.white.display`),x.t(`jig.chtml.keywords.white.global`),x.t(`jig.chtml.keywords.white.local`)),i=t.keywords.add(x.t(`jig.chtml.keywords.space.display`),x.t(`jig.chtml.keywords.space.global`),x.t(`jig.chtml.keywords.space.local`));t.keywords.default=e.background===`white`?r:e.background===`space`?i:n;let a=await o.instance.editor.getKeywords(t);if(a.status!==L.Cancel){if(a.status===L.None)return e.background;if(a.status===L.OK||a.status===L.Keyword)return a.stringResult?a.stringResult===`White`?`white`:a.stringResult===`Space`?`space`:`black`:e.background}}async promptInitialView(){let e=Q(),t=new f(x.t(`jig.chtml.initialView`));t.allowNone=!0;let n=t.keywords.add(x.t(`jig.chtml.keywords.extents.display`),x.t(`jig.chtml.keywords.extents.global`),x.t(`jig.chtml.keywords.extents.local`)),r=t.keywords.add(x.t(`jig.chtml.keywords.current.display`),x.t(`jig.chtml.keywords.current.global`),x.t(`jig.chtml.keywords.current.local`));t.keywords.default=e.initialView===`current`?r:n;let i=await o.instance.editor.getKeywords(t);if(i.status!==L.Cancel){if(i.status===L.None)return e.initialView;if(i.status===L.OK||i.status===L.Keyword)return i.stringResult?i.stringResult===`Current`?`current`:`fit`:e.initialView}}async promptViewerMode(){let e=Q(),t=new f(x.t(`jig.chtml.viewerMode`));t.allowNone=!0;let n=t.keywords.add(x.t(`jig.chtml.keywords.view.display`),x.t(`jig.chtml.keywords.view.global`),x.t(`jig.chtml.keywords.view.local`)),r=t.keywords.add(x.t(`jig.chtml.keywords.measure.display`),x.t(`jig.chtml.keywords.measure.global`),x.t(`jig.chtml.keywords.measure.local`));t.keywords.default=e.viewerMode===`view`?n:r;let i=await o.instance.editor.getKeywords(t);if(i.status!==L.Cancel){if(i.status===L.None)return e.viewerMode;if(i.status===L.OK||i.status===L.Keyword)return i.stringResult?i.stringResult===`View`?`view`:`measure`:e.viewerMode}}},sy={version:`1.7.8`},cy=class{constructor(e={}){this.options=e,this.name=`HtmlPlugin`,this.version=sy.version,this.description=`HTML export (-chtml) command`,this.registeredCommands=[]}onLoad(e,t){let n=se.SYSTEMT_COMMAND_GROUP_NAME,r=new oy(this.options);t.addCommand(n,`-chtml`,`-chtml`,r),this.registeredCommands.push({group:n,name:`-chtml`}),t.lookupGlobalCmd(`chtml`)||(t.addCommand(n,`chtml`,`chtml`,r),this.registeredCommands.push({group:n,name:`chtml`}))}onUnload(e,t){for(let e of this.registeredCommands)t.removeCmd(e.group,e.name);this.registeredCommands=[]}};async function ly(e={}){return e.viewerRuntimeUrl!=null&&function(e){_v={..._v,...e}}(e),new cy(ey())}export{lv as n,dv as r,pv as t};