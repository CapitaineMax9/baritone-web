"""Dessine l'icône de Baritone Web (pioche en diamant en pixel art, dessin original) en PNG.

Usage : python3 tools/icone.py <dossier de sortie>
Crée icon-180.png (iPhone) et icon-512.png (Android, manifeste).
"""
import sys
from PIL import Image

# 16 x 16 pixels : . = fond, D = diamant clair, d = diamant foncé, B = bord sombre,
# M = manche clair, m = manche foncé
DESSIN = [
    "................",
    "....BBBBBB......",
    "...BDDDDDDBB....",
    "....BddddDDDB...",
    ".......BBdDDDB..",
    "........BmBdDDB.",
    ".......BmMB.BdDB",
    "......BmMB...BdB",
    ".....BmMB.....BB",
    "....BmMB........",
    "...BmMB.........",
    "..BmMB..........",
    ".BmMB...........",
    "BmMB............",
    "BBB.............",
    "................",
]
COULEURS = {
    "D": (93, 236, 245, 255),
    "d": (43, 170, 180, 255),
    "B": (24, 24, 24, 255),
    "M": (150, 108, 62, 255),
    "m": (96, 66, 36, 255),
}
FOND = (40, 40, 40, 255)
FOND_BORD = (24, 24, 24, 255)


def icone(taille):
    marge = taille // 8  # zone sûre : iOS arrondit les coins
    pixel = (taille - 2 * marge) // 16
    origine = (taille - 16 * pixel) // 2
    image = Image.new("RGBA", (taille, taille), FOND)
    # Léger damier « terre sombre » comme la page web
    case = max(1, taille // 8)
    for y in range(0, taille, case):
        for x in range(0, taille, case):
            if (x // case + y // case) % 2 == 0:
                for yy in range(y, min(y + case, taille)):
                    for xx in range(x, min(x + case, taille)):
                        image.putpixel((xx, yy), (34, 34, 34, 255))
    for j, ligne in enumerate(DESSIN):
        for i, c in enumerate(ligne):
            if c in COULEURS:
                for yy in range(pixel):
                    for xx in range(pixel):
                        image.putpixel((origine + i * pixel + xx, origine + j * pixel + yy), COULEURS[c])
    return image


if __name__ == "__main__":
    sortie = sys.argv[1]
    for taille in (180, 512):
        icone(taille).save(f"{sortie}/icon-{taille}.png", optimize=True)
