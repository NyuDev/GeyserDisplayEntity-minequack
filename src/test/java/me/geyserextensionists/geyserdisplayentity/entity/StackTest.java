package me.geyserextensionists.geyserdisplayentity.entity;

import java.util.*;

public class StackTest {
    static int fails = 0;
    static HeadTextStack.Head head(long id, float x, float top, float z, boolean name) {
        HeadTextStack.Head h = new HeadTextStack.Head(); h.id = id; h.x = x; h.top = top; h.z = z; h.name = name; return h;
    }
    static HeadTextStack.Text text(float x, float bottom, float z, int lines, long owner) {
        HeadTextStack.Text t = new HeadTextStack.Text(); t.x = x; t.bottom = bottom; t.z = z; t.lines = lines; t.owner = owner; return t;
    }
    static void check(String what, boolean ok) { System.out.println((ok ? "ok   " : "FAIL ") + what); if (!ok) fails++; }
    static boolean near(float a, float b) { return Math.abs(a - b) < 0.001f; }

    public static void main(String[] a) {
        // 1. capture : joueur (tete 1,8), pseudo Bedrock visible, infos du modo 3 lignes a 1,8 + 0,57
        List<HeadTextStack.Head> hs = List.of(head(7, 0, 1.8f, 0, true));
        HeadTextStack.Text ov = text(0, 2.37f, 0, 3, -1);
        HeadTextStack.assign(hs, List.of(ov));
        check("infos montees au-dessus du pseudo : lift " + ov.lift, ov.owner == 7 && near(ov.bottom + ov.lift, 1.8f + HeadTextStack.NAME_CLEAR));

        // 2. infos + resultat des des au meme endroit (deux poids differents vus par deux regards) : l'un sur l'autre
        HeadTextStack.Text a1 = text(0, 2.37f, 0, 3, -1), a2 = text(0, 2.68f, 0, 1, -1);
        HeadTextStack.assign(hs, List.of(a2, a1));
        float top1 = a1.bottom + a1.lift + 3 * HeadTextStack.TEXT_LINE;
        check("pas de chevauchement : bas du 2e " + (a2.bottom + a2.lift) + " >= haut du 1er " + top1, a2.bottom + a2.lift >= top1 + HeadTextStack.GAP - 0.001f);

        // 3. texte deja assez haut : ne bouge pas
        HeadTextStack.Text haut = text(0, 3.2f, 0, 1, -1);
        HeadTextStack.assign(hs, List.of(haut));
        check("texte deja au-dessus : lift 0", near(haut.lift, 0));

        // 4. texte a 1 bloc de cote : pas a lui
        HeadTextStack.Text voisin = text(1.0f, 2.37f, 0, 1, -1);
        HeadTextStack.assign(hs, List.of(voisin));
        check("texte voisin : pas rattache", voisin.owner == -1 && near(voisin.lift, 0));

        // 5. joueur qui court : le texte a 1,5 bloc de retard reste rattache
        HeadTextStack.Text court = text(1.5f, 2.37f, 0, 1, 7);
        HeadTextStack.assign(hs, List.of(court));
        check("joueur qui court : reste rattache", court.owner == 7 && court.lift > 0);

        // 6. sa propre tete (pas de pseudo) : seul le chevauchement compte
        List<HeadTextStack.Head> self = List.of(head(1, 0, 1.8f, 0, false));
        HeadTextStack.Text s1 = text(0, 2.37f, 0, 1, -1), s2 = text(0, 2.5f, 0, 1, -1);
        HeadTextStack.assign(self, List.of(s1, s2));
        check("sa tete : le 1er ne bouge pas", near(s1.lift, 0));
        check("sa tete : le 2e passe au-dessus du 1er", near(s2.bottom + s2.lift, 2.37f + HeadTextStack.TEXT_LINE + HeadTextStack.GAP));

        // 7. panneau fixe 3,2 blocs au-dessus de la tete : pas touche
        HeadTextStack.Text panneau = text(0.2f, 5.0f, 0.1f, 6, -1);
        HeadTextStack.assign(hs, List.of(panneau));
        check("panneau haut : lift 0", near(panneau.lift, 0));

        // 8. deux joueurs cote a cote (1 bloc) : chacun ses textes
        List<HeadTextStack.Head> deux = List.of(head(7, 0, 1.8f, 0, true), head(8, 1.0f, 1.8f, 0, true));
        HeadTextStack.Text t7 = text(0, 2.37f, 0, 1, -1), t8 = text(1.0f, 2.37f, 0, 1, -1);
        HeadTextStack.assign(deux, List.of(t7, t8));
        check("deux joueurs : chacun le sien", t7.owner == 7 && t8.owner == 8 && near(t7.lift, t8.lift));

        // 9. accroupi (tete 1,5) : la pile suit
        List<HeadTextStack.Head> acc = List.of(head(7, 0, 1.5f, 0, true));
        HeadTextStack.Text ta = text(0, 2.07f, 0, 1, -1);
        HeadTextStack.assign(acc, List.of(ta));
        check("accroupi : meme ecart", near(ta.bottom + ta.lift, 1.5f + HeadTextStack.NAME_CLEAR));

        // 10. pseudo invisible d'un joueur invisible (texte 0,25 plus bas, pas de pseudo Bedrock)
        List<HeadTextStack.Head> inv = List.of(head(7, 0, 1.8f, 0, false));
        HeadTextStack.Text ti = text(0, 2.12f, 0, 3, -1);
        HeadTextStack.assign(inv, List.of(ti));
        check("invisible : ne bouge pas", near(ti.lift, 0));

        // 11. texte loin au-dessus (5 blocs) ou sous les pieds : pas rattache
        HeadTextStack.Text loin = text(0, 7.0f, 0, 1, -1), dessous = text(0, 0.5f, 0, 1, -1);
        HeadTextStack.assign(hs, List.of(loin, dessous));
        check("hors fenetre : pas rattache", loin.owner == -1 && dessous.owner == -1);
        // 12. petits textes (echelle 0,5, 2 lignes) : le suivant se pose juste au-dessus, a leur vraie taille
        HeadTextStack.Text p1 = text(0, 2.37f, 0, 2, -1), p2 = text(0, 2.40f, 0, 1, -1);
        p1.scale = 0.5f; p2.scale = 0.5f;
        HeadTextStack.assign(hs, List.of(p1, p2));
        float haut1 = p1.bottom + p1.lift + 2 * HeadTextStack.TEXT_LINE * 0.5f;
        check("petits textes : 2e a " + (p2.bottom + p2.lift) + " sur le 1er (haut " + haut1 + ")", near(p2.bottom + p2.lift, haut1 + HeadTextStack.GAP));
        System.out.println(fails == 0 ? "TOUT BON" : fails + " ECHEC(S)");
        System.exit(fails == 0 ? 0 : 1);
    }
}
