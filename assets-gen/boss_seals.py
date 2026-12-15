"""Advera rematch seals. Each character maps to one pixel on the 16x16 item grid."""

from PIL import Image, ImageColor

from art_lib import PAL

_COLORS = {
    # Ink, pearl and gold
    "#": "#171421", "W": "#fffef6", "Y": "#fff3a1", "G": "#ffc440", "g": "#e47c23",
    "b": "#964126", "o": "#602338",
    # Fire, copper and bone
    "R": "#ff7951", "r": "#ef3339", "x": "#ac1931", "X": "#711936", "I": "#ffe6c1",
    "i": "#d9a67f", "t": "#ad6454",
    # Silver, steel and amethyst
    "S": "#dbe4fa", "s": "#99a1c4", "k": "#5c5b80", "K": "#363550", "V": "#f5bdff",
    "v": "#ae6bff", "p": "#7435bf", "P": "#482064",
    # Leaf and jade
    "L": "#e6ff8a", "l": "#98e840", "M": "#46ce50", "m": "#139954", "n": "#0f6350",
    "N": "#0b3933",
    # Frost and spectral light
    "C": "#c8f6ff", "c": "#69dfff", "B": "#2c9ce9", "a": "#2859b9", "A": "#242764",
    "F": "#bcfff1", "f": "#52f4c6", "j": "#24b8aa", "J": "#126068",
    # Blue scales
    "D": "#76c7cf", "d": "#3881a2", "z": "#204866", "Z": "#162b46",
    # Ghast skin, tear tracks and rust-red markings
    "w": "#e5e2df", "h": "#c2bdc1", "u": "#8c8796", "q": "#c47e7a", "e": "#9a444a",
}
_PALETTE = {key: ImageColor.getcolor(color, "RGBA") for key, color in _COLORS.items()}
_PALETTE["."] = PAL["transparent"]

_SEALS = {
    # The courtyard serpent coils around a gold-mounted scale.
    "tf_naga_seal": (
        "......#####.....",
        "....##LllMM##...",
        "...#WMmmmMLlm#..",
        "..#lMmmn####Mm#.",
        "..#MmnnmYG#G#mM#",
        ".#lmN#nmmg#gmmn#",
        ".#Mn##NNnmmnnN#.",
        "#lmN#N#GG##I#r#.",
        "#MmN##YLlG#N##r#",
        "#mnN#gLMMm#N##n#",
        "#lMmN#gmnb#NmMn#",
        ".#MmMn#gb#nmMn#.",
        "..#mnmm##lmMn#..",
        "...#nmnMmmmn#...",
        "....##Nnnn##....",
        "......####......",
    ),
    # A jeweled crown and two glints of the Lich's orbiting shields.
    "tf_lich_seal": (
        ".......##.......",
        "..##..#YG#..##..",
        ".#YG##GGgG##Gg#.",
        ".#gYGGg##gGggb#.",
        "..#GGb#fm#bGg#..",
        ".##bggg##ggbb##.",
        "#G#WIWWWIIIii#G#",
        "#g#I###WI###i#g#",
        "#b#W#v#Ii#v#i#b#",
        "#g#i##IIii##t#g#",
        ".#b#iIW##IIt#b#.",
        "..#vP#WIii#Pv#..",
        "..#pp#I##i#pp#..",
        "...#gg#Vv#gb#...",
        "....###vp###....",
        ".......##.......",
    ),
    # A speckled cap above a bronze bull ring from the Labyrinth.
    "tf_minoshroom_seal": (
        "......####......",
        "..#..#RWWr#..#..",
        ".#W##RrIrrR##I#.",
        "#I##RrrrrrIWx#I#",
        "#I#RrWWrrrrIx#i#",
        "#i#rrIIrIWrrx#t#",
        "#gt#xxrrrxxx#gb#",
        ".#it#XiiitX#gb#.",
        ".#bgtIWWIittgb#.",
        "..#btbbbbbbtb#..",
        "..#oGY#tt#Ggo#..",
        "...#o#itti#o#...",
        "....#i#oo#i#....",
        "....#bG##gb#....",
        ".....##Gg##.....",
        ".......##.......",
    ),
    # Three fire-swamp maws surrounding a drop of fiery blood.
    "tf_hydra_seal": (
        ".....#...#......",
        "....#D###d#.....",
        "....#cDDdz#.....",
        "....#dz#GgD#....",
        "...##zdzzzz##...",
        "..#D#Zd##I##D#..",
        ".#DDd#zDdz#dDD#.",
        "#dYgzz#dd#zzgYd#",
        "#zzzdz#zZ#zdzzz#",
        ".#I#Dd#rr#dD#I#.",
        "..##d#RYR#dd##..",
        "...#zgWrrxgz#...",
        "....#Grxxxg#....",
        ".....#Gxxb#.....",
        "......#Gg#......",
        ".......##.......",
    ),
    # An empty knightmetal helm, lit only by a ghostly visor.
    "tf_knight_phantom_seal": (
        "...#........#...",
        ".##I#.####.#i##.",
        "#WI###SWSs###Is#",
        "#is#sWSWSksk#st#",
        "#st#DddSsddd#tk#",
        ".#kzSCSSSssDzk#.",
        "#p#D###Ws###d#p#",
        "#vp#Ffj##jfF#pv#",
        "#pP#JjFffFjJ#Pp#",
        "#P#D##JffJ##d#P#",
        ".#zd#D#fj#d#dz#.",
        "..#D#d#jJ#d#d#..",
        "...#DddSDdzz#...",
        "....##gYGg##....",
        "......#Gg#......",
        ".......##.......",
    ),
    # A closed-eyed cube with grey tear marks and rust-red tentacle tips.
    "tf_ur_ghast_seal": (
        "..############..",
        "..#WWWwwwwhqe#..",
        "..#qWhWWwwqee#..",
        "..#WwWWWWwwwq#..",
        "..#W###WW###w#..",
        ".##WWuWWwwuwh##.",
        "#w#WWhWwwwhwh#w#",
        "#e#qhWwwwwhqe#e#",
        ".##hwww##wwwh##.",
        "#w#qwhwwwwhhq#h#",
        "#e#eqhhhhhhqe#e#",
        ".#.#k#k##k#k#.#.",
        "..#wh#w##q#hw#..",
        "..#e##q##w##e#..",
        "...#.#e##e#.#...",
        "......#..#......",
    ),
    # Three pairs of ice-blue horns fan out from a shaggy ruff above an ice bomb.
    "tf_alpha_yeti_seal": (
        "..##........##..",
        ".#Cc#......#cB#.",
        ".#cBa######aBa#.",
        ".#BaCWCSSCWBaB#.",
        ".##CWWSWSWSSC##.",
        "#cBCWSSWWSCCBac#",
        ".#BaWa#SS#aWaB#.",
        "..#WAr#ss#rAS#..",
        ".#WScBaAAaBcSW#.",
        "#cBWS#cccc#SWBa#",
        ".#aWSW#aA#SWsa#.",
        "..#WS#CccB#Ws#..",
        "..#s#GWcBag#s#..",
        "...#.#Gaag#.#...",
        "......#Gg#......",
        ".......##.......",
    ),
    # The Aurora Palace as a crown of ice above a floating frost crystal.
    "tf_snow_queen_seal": (
        ".......##.......",
        "......#Wc#......",
        "...#..#Wc#..#...",
        "..#W##CCBv##C#..",
        "..#WC#CCBv#CV#..",
        ".##Cc#cfBv#cv##.",
        "#W##cBjfcVvp##V#",
        "#VC#cBjCcVpv#Vv#",
        "#vvBcf#YG#cVvpP#",
        ".#pv#YGggb#vpP#.",
        ".#YGgb####bggg#.",
        ".#gb###Wc###bb#.",
        "..##.#WCfj#.##..",
        ".....#fccB#.....",
        "......#ja#......",
        ".......##.......",
    ),
    # Carved stone, a blue iris and red accents for the awakened Bronze Dungeon guardian.
    "aether_slider_seal": (
        "......####......",
        "..####srxk####..",
        ".#YGsk#Rr#ssGg#.",
        "#Yg#kK#rx#Kk#gb#",
        "#G#sKkkkkkKKk#g#",
        "#skk########kks#",
        "#kK#WWBcaBCW#Kk#",
        "#kkICcW##acCIkk#",
        "#kk#IcB##Bci#kK#",
        "#kKk#ScccBi#kKk#",
        "#G#kK######Kk#g#",
        "#gb#ks#rx#kk#gb#",
        ".#bbKk#Rr#kKbb#.",
        "..####krxk####..",
        "......####......",
        "................",
    ),
    # Silver feathers framing a golden victory medal.
    "aether_valkyrie_queen_seal": (
        ".#............#.",
        "#W#..........#W#",
        "#IW#........#WI#",
        "#SWW##....##WWS#",
        "#kSSWg#..#gWSSk#",
        "#WWsiG####GisWW#",
        "#SWIk#YGGg#kIWS#",
        ".#sk#YgbbgG#ks#.",
        ".#WW#GbYGbg#WW#.",
        "..#S#GYWWYg#S#..",
        "..#W#gbYGbg#W#..",
        "...#S#gGgg#S#...",
        "....#g#Cc#g#....",
        ".....#GBag#.....",
        "......#gb#......",
        ".......##.......",
    ),
    # A returning ice orb inside a whorl of solar flames.
    "aether_sun_spirit_seal": (
        "......###.......",
        "..####rgg#...#..",
        ".#xgr##rG#.##r#.",
        "..#gG##Ggr#xgg#.",
        "..#rGggYGggGGr#.",
        "...#gYGYGGGg###.",
        ".##rgY#Cc#Yg##x#",
        "#gGgG#WFfc#YGrg#",
        "#grGY#CfcB#GgGg#",
        "#x##gY#Ba#Ygr##.",
        ".###ggYGGYGg#...",
        ".#rGGggGYggGr#..",
        ".#ggx#rgG##Gg#..",
        ".#r##.#Gr##rgx#.",
        "..#...#ggr####..",
        ".......###......",
    ),
}


def draw_seal(name: str) -> Image.Image:
    """Render a seal without resampling or partially transparent edge pixels."""
    rows = _SEALS[name]
    if len(rows) != 16 or any(len(row) != 16 for row in rows):
        raise ValueError(f"{name} must have exactly 16 rows of 16 pixels")
    image = Image.new("RGBA", (16, 16))
    image.putdata([_PALETTE[pixel] for row in rows for pixel in row])
    return image
