// Colour tokens. TONES: [night ground, night ink, day ground, day ink].
const TONES={
 b1:['#1C2E46','#7FA6D2','#2C5B8A','#BBD5EE'],b2:['#15202F','#6C92BD','#CADDEE','#2C5B8A'],b3:['#2B4668','#9DBBDA','#7FA9D0','#143252'],
 o1:['#3A2A14','#C49A5A','#E8B75A','#69440B'],o2:['#251C10','#B28B4B','#F3DDB0','#8A5C14'],o3:['#5A4120','#DDB676','#A8711F','#FDF1DA']};
const UI={
 night:{ground:'#0C0E13',card:'#1A1E27',line:'#7A8190',text:'#EDEAE2',muted:'#B4B7BE',solid:'#EDEAE2',onSolid:'#12141A',blue:'#8FB2D8',ochre:'#DDB473',focus:'#FFFFFF'},
 day:{ground:'#F2EEE4',card:'#E2DCCD',line:'#6E695D',text:'#1B1D22',muted:'#4E5158',solid:'#1B1D22',onSolid:'#F2EEE4',blue:'#2C5B8A',ochre:'#8A5C14',focus:'#000000'}};
if(typeof module!='undefined')module.exports={TONES,UI};
