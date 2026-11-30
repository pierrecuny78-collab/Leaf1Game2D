import 'dart:convert';
import 'dart:math' as math;
import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:shared_preferences/shared_preferences.dart';

Future<void> main() async {
  WidgetsFlutterBinding.ensureInitialized();
  await SystemChrome.setPreferredOrientations(const [DeviceOrientation.landscapeLeft, DeviceOrientation.landscapeRight]);
  runApp(const Leaf2GamesApp());
}

class Leaf2GamesApp extends StatelessWidget {
  const Leaf2GamesApp({super.key});
  @override
  Widget build(BuildContext context) => MaterialApp(
    title: 'Leaf2Games2D',
    debugShowCheckedModeBanner: false,
    theme: ThemeData(colorScheme: ColorScheme.fromSeed(seedColor: const Color(0xFF62B86F), brightness: Brightness.dark), useMaterial3: true, scaffoldBackgroundColor: const Color(0xFF101A18)),
    home: const GameHomePage(),
  );
}

class PlayerProfile {
  PlayerProfile({required this.name});
  String name;
  int level = 1, xp = 0, coins = 250, eggs = 0, creatures = 0, hatchCount = 0, playerX = 7, playerY = 5;
  String lastRarity = 'Aucune';
  Map<String, Object> toJson() => {'name':name,'level':level,'xp':xp,'coins':coins,'eggs':eggs,'creatures':creatures,'hatchCount':hatchCount,'playerX':playerX,'playerY':playerY,'lastRarity':lastRarity};
  factory PlayerProfile.fromJson(Map<String,dynamic> j, String fallback) {
    final p=PlayerProfile(name:j['name'] as String? ?? fallback);
    p.level=(j['level'] as num?)?.toInt() ?? 1; p.xp=(j['xp'] as num?)?.toInt() ?? 0;
    p.coins=(j['coins'] as num?)?.toInt() ?? 250; p.eggs=(j['eggs'] as num?)?.toInt() ?? 0;
    p.creatures=(j['creatures'] as num?)?.toInt() ?? 0; p.hatchCount=(j['hatchCount'] as num?)?.toInt() ?? 0;
    p.playerX=(j['playerX'] as num?)?.toInt() ?? 7; p.playerY=(j['playerY'] as num?)?.toInt() ?? 5;
    p.lastRarity=j['lastRarity'] as String? ?? 'Aucune'; return p;
  }
  void gainXp(int amount) { xp+=amount; while (xp>=level*100) { xp-=level*100; level++; } }
}

class GameHomePage extends StatefulWidget {
  const GameHomePage({super.key});
  @override
  State<GameHomePage> createState()=>_GameHomePageState();
}
class _GameHomePageState extends State<GameHomePage> {
  late List<PlayerProfile> profiles=List.generate(3,(i)=>PlayerProfile(name:'Aventurier ${i+1}'));
  int activeProfile=0;
  bool ready=false;
  String status='Bienvenue dans Brumefeuille';
  PlayerProfile get player=>profiles[activeProfile];

  @override
  void initState(){super.initState();_loadProfiles();}
  Future<void> _loadProfiles() async {
    final prefs=await SharedPreferences.getInstance();
    final raw=prefs.getString('leaf2games2d.profiles.v1');
    if(raw!=null){try{final list=jsonDecode(raw) as List<dynamic>;for(var i=0;i<math.min(3,list.length);i++){profiles[i]=PlayerProfile.fromJson(list[i] as Map<String,dynamic>,'Aventurier ${i+1}');}}catch(_){status='Sauvegarde illisible : profils par défaut chargés';}}
    if(mounted)setState(()=>ready=true);
  }
  Future<void> _save(String message) async {
    final prefs=await SharedPreferences.getInstance();
    await prefs.setString('leaf2games2d.profiles.v1',jsonEncode(profiles.map((p)=>p.toJson()).toList()));
    if(mounted)setState(()=>status=message);
  }
  Future<void> _move(int dx,int dy) async {
    setState((){player.playerX=(player.playerX+dx).clamp(0,14).toInt();player.playerY=(player.playerY+dy).clamp(0,7).toInt();});
    await _save('Exploration sauvegardée');
  }
  Future<void> _collectEgg() async {
    setState((){player.eggs++;player.coins+=100;player.gainXp(35);});
    await _save('Œuf trouvé : +100 pièces · +35 XP');
  }
  Future<void> _hatchEgg() async {
    if(player.eggs<=0){setState(()=>status='Aucun œuf dans l’inventaire');return;}
    final roll=math.Random().nextInt(100);
    final guaranteed=(player.hatchCount+1)%10==0;
    final rarity=guaranteed?'Épique':roll<60?'Commune':roll<85?'Rare':roll<97?'Épique':'Légendaire';
    setState((){player.eggs--;player.creatures++;player.hatchCount++;player.lastRarity=rarity;});
    await _save('Éclosion : créature $rarity obtenue');
  }
  Future<void> _battle() async {
    setState((){player.coins+=150;player.gainXp(120);});
    await _save('Victoire d’entraînement : +150 pièces · +120 XP');
  }
  Future<void> _switchProfile(int index) async {setState(()=>activeProfile=index);await _save('Profil ${index+1} chargé');}
  void _moveTo(Offset local,Size size) {
    setState(() { player.playerX=(local.dx/size.width*15).floor().clamp(0,14).toInt(); player.playerY=(local.dy/size.height*8).floor().clamp(0,7).toInt(); });
    _save('Position sauvegardée');
  }

  @override
  Widget build(BuildContext context) {
    if(!ready)return const Scaffold(body:Center(child:CircularProgressIndicator()));
    return Scaffold(
      appBar:AppBar(title:const Text('LEAF2GAMES2D'),actions:[IconButton(tooltip:'Sauvegarder',onPressed:()=>_save('Sauvegarde terminée'),icon:const Icon(Icons.save_outlined))]),
      body:SafeArea(child:Focus(autofocus:true,onKeyEvent:(node,event){
        if(event is! KeyDownEvent) return KeyEventResult.ignored;
        switch(event.logicalKey){
          case LogicalKeyboardKey.arrowUp: _move(0,-1); return KeyEventResult.handled;
          case LogicalKeyboardKey.arrowDown: _move(0,1); return KeyEventResult.handled;
          case LogicalKeyboardKey.arrowLeft: _move(-1,0); return KeyEventResult.handled;
          case LogicalKeyboardKey.arrowRight: _move(1,0); return KeyEventResult.handled;
        }
        return KeyEventResult.ignored;
      },child:LayoutBuilder(builder:(context,c){
        final game=_gamePanel(), controls=_controlsPanel();
        return SingleChildScrollView(padding:const EdgeInsets.all(14),child:c.maxWidth>720
          ?Row(crossAxisAlignment:CrossAxisAlignment.start,children:[Expanded(flex:3,child:game),const SizedBox(width:14),Expanded(flex:2,child:controls)])
          :Column(children:[game,const SizedBox(height:14),controls]));
      }))),
    );
  }
  Widget _gamePanel()=>Column(crossAxisAlignment:CrossAxisAlignment.stretch,children:[
    Wrap(spacing:8,children:List.generate(3,(i)=>ChoiceChip(label:Text('Profil ${i+1}'),selected:activeProfile==i,onSelected:(_)=>_switchProfile(i)))),
    const SizedBox(height:10),
    Wrap(spacing:8,runSpacing:8,children:[
      _stat('Niveau','${player.level}',Icons.stars),_stat('XP','${player.xp}',Icons.bolt),
      _stat('Pièces','${player.coins}',Icons.monetization_on),_stat('Œufs','${player.eggs}',Icons.egg_alt),
      _stat('Créatures','${player.creatures}',Icons.pets)]),
    const SizedBox(height:10),
    ClipRRect(borderRadius:BorderRadius.circular(14),child:AspectRatio(aspectRatio:16/9,child:LayoutBuilder(builder:(context,c)=>GestureDetector(
      onTapDown:(d)=>_moveTo(d.localPosition,Size(c.maxWidth,c.maxHeight)),
      child:CustomPaint(painter:PixelWorldPainter(playerX:player.playerX,playerY:player.playerY),child:const SizedBox.expand()))))),
    const SizedBox(height:8),
    Text(status,textAlign:TextAlign.center,style:TextStyle(color:Theme.of(context).colorScheme.secondary,fontSize:12)),
  ]);
  Widget _stat(String title,String value,IconData icon)=>Container(
    padding:const EdgeInsets.symmetric(horizontal:10,vertical:8),
    decoration:BoxDecoration(color:const Color(0xFF1D302A),borderRadius:BorderRadius.circular(10)),
    child:Row(mainAxisSize:MainAxisSize.min,children:[Icon(icon,size:16,color:const Color(0xFF9BE3A2)),const SizedBox(width:5),Text('$title $value',style:const TextStyle(fontSize:12))]));
  Widget _controlsPanel()=>Column(crossAxisAlignment:CrossAxisAlignment.stretch,children:[
    Text('ACTIONS',style:Theme.of(context).textTheme.titleSmall),
    Wrap(spacing:8,runSpacing:8,children:[
      FilledButton.icon(onPressed:_collectEgg,icon:const Icon(Icons.egg_alt),label:const Text('Trouver un œuf')),
      FilledButton.tonalIcon(onPressed:_hatchEgg,icon:const Icon(Icons.auto_awesome),label:const Text('Faire éclore')),
      FilledButton.tonalIcon(onPressed:_battle,icon:const Icon(Icons.sports_martial_arts),label:const Text('Combat test'))]),
    const SizedBox(height:16),Text('DÉPLACEMENT',style:Theme.of(context).textTheme.titleSmall),
    Center(child:Column(children:[
      IconButton.filledTonal(onPressed:()=>_move(0,-1),icon:const Icon(Icons.keyboard_arrow_up)),
      Row(mainAxisSize:MainAxisSize.min,children:[
        IconButton.filledTonal(onPressed:()=>_move(-1,0),icon:const Icon(Icons.keyboard_arrow_left)),
        IconButton.filledTonal(onPressed:()=>_move(0,1),icon:const Icon(Icons.keyboard_arrow_down)),
        IconButton.filledTonal(onPressed:()=>_move(1,0),icon:const Icon(Icons.keyboard_arrow_right))]) ])),
    Text('Dernière créature : ${player.lastRarity}',style:const TextStyle(color:Color(0xFFB7DCC0))),
    const SizedBox(height:10),
    const Text('Mode solo hors ligne actif. Le multijoueur en ligne nécessitera un serveur et un protocole de synchronisation.',style:TextStyle(fontSize:12,color:Colors.white70)),
  ]);
}

class PixelWorldPainter extends CustomPainter {
  PixelWorldPainter({required this.playerX,required this.playerY});
  final int playerX,playerY;
  @override
  void paint(Canvas canvas,Size size) {
    canvas.save();canvas.scale(size.width/480,size.height/270);
    final p=Paint()..isAntiAlias=false;
    canvas.drawRect(const Rect.fromLTWH(0,0,480,270),p..color=const Color(0xFF75B96B));
    for(var y=0;y<8;y++){for(var x=0;x<15;x++){
      final color=(x+y)%3==0?const Color(0xFF6EAD61):const Color(0xFF7DBD70);
      canvas.drawRect(Rect.fromLTWH(x*32.0,y*32.0,32,32),p..color=color);
    }}
    for(var x=0;x<15;x++){canvas.drawRect(Rect.fromLTWH(x*32.0,224,32,16),p..color=const Color(0xFFB7A27B));}
    canvas.drawRect(const Rect.fromLTWH(350,24,92,54),p..color=const Color(0xFF4A9BC1));
    canvas.drawRect(const Rect.fromLTWH(358,30,70,38),p..color=const Color(0xFF70C5D8));
    for(final point in const [Offset(70,55),Offset(125,160),Offset(420,160),Offset(275,48)]){
      canvas.drawRect(Rect.fromLTWH(point.dx+8,point.dy+24,12,24),p..color=const Color(0xFF795438));
      canvas.drawRect(Rect.fromLTWH(point.dx,point.dy,30,30),p..color=const Color(0xFF286B43));
      canvas.drawRect(Rect.fromLTWH(point.dx+6,point.dy+5,18,18),p..color=const Color(0xFF3D9254));
    }
    final px=playerX*32.0+8,py=playerY*30.0+2;
    canvas.drawRect(Rect.fromLTWH(px+5,py+2,14,12),p..color=const Color(0xFFFFD3A0));
    canvas.drawRect(Rect.fromLTWH(px+3,py,18,6),p..color=const Color(0xFF513A2D));
    canvas.drawRect(Rect.fromLTWH(px+3,py+14,18,14),p..color=const Color(0xFF3B6BC4));
    canvas.drawRect(Rect.fromLTWH(px+3,py+27,7,5),p..color=const Color(0xFF46352D));
    canvas.drawRect(Rect.fromLTWH(px+14,py+27,7,5),p..color=const Color(0xFF46352D));
    canvas.restore();
  }
  @override
  bool shouldRepaint(covariant PixelWorldPainter old)=>old.playerX!=playerX||old.playerY!=playerY;
}
