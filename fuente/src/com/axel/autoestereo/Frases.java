package com.axel.autoestereo;

import java.text.Normalizer;
import java.util.Locale;

/** Lo que mas se dice con un pasajero, guardado en la app: funciona sin internet. Español, ingles, chino y frances. */
final class Frases {
    static final String[] IDS = {"es", "en", "zh", "fr"};
    static final String[][] TODAS = {
        {"Hola, buenos días", "Hello, good morning", "你好，早上好", "Bonjour"},
        {"Buenas noches", "Good evening", "晚上好", "Bonsoir"},
        {"¿Cómo se llama?", "What is your name?", "您叫什么名字？", "Comment vous appelez-vous ?"},
        {"¿A dónde va?", "Where are you going?", "您要去哪里？", "Où allez-vous ?"},
        {"¿Es esta la dirección correcta?", "Is this the correct address?", "这个地址对吗？", "Est-ce la bonne adresse ?"},
        {"Póngase el cinturón, por favor", "Please fasten your seat belt", "请系好安全带", "Attachez votre ceinture, s'il vous plaît"},
        {"Hay mucho tráfico", "There is a lot of traffic", "路上很堵", "Il y a beaucoup de circulation"},
        {"Llegamos en diez minutos", "We will arrive in ten minutes", "我们十分钟后到", "Nous arrivons dans dix minutes"},
        {"Ya llegamos", "We have arrived", "我们到了", "Nous sommes arrivés"},
        {"¿Dónde quiere que lo deje?", "Where would you like me to drop you off?", "您想在哪里下车？", "Où voulez-vous que je vous dépose ?"},
        {"El pago es en efectivo", "Payment is in cash", "请付现金", "Le paiement se fait en espèces"},
        {"No tengo cambio", "I don't have change", "我没有零钱", "Je n'ai pas de monnaie"},
        {"¿Tiene frío o calor?", "Are you cold or hot?", "您觉得冷还是热？", "Avez-vous froid ou chaud ?"},
        {"¿Quiere que ponga música?", "Would you like some music?", "您想听音乐吗？", "Voulez-vous de la musique ?"},
        {"¿Lleva equipaje?", "Do you have luggage?", "您有行李吗？", "Avez-vous des bagages ?"},
        {"No olvide sus cosas", "Don't forget your belongings", "请别忘了您的东西", "N'oubliez pas vos affaires"},
        {"Escríbalo aquí, por favor", "Please write it here", "请写在这里", "Écrivez-le ici, s'il vous plaît"},
        {"Hable más despacio, por favor", "Please speak more slowly", "请说慢一点", "Parlez plus lentement, s'il vous plaît"},
        {"No entiendo", "I don't understand", "我听不懂", "Je ne comprends pas"},
        {"Sí", "Yes", "是的", "Oui"},
        {"No", "No", "不是", "Non"},
        {"¿Necesita ayuda?", "Do you need help?", "您需要帮助吗？", "Avez-vous besoin d'aide ?"},
        {"Muchas gracias", "Thank you very much", "非常感谢", "Merci beaucoup"},
        {"Que tenga buen viaje", "Have a good trip", "祝您旅途愉快", "Bon voyage"}};
    static String limpia(String s) { return Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT).replaceAll("[\\p{P}\\p{S}\\s]+", " ").trim(); }
    private static int col(String id) { for (int i = 0; i < IDS.length; i++) if (IDS[i].equals(id)) return i; return -1; }
    /** La traduccion guardada, o vacio. */
    static String busca(String dicho, String de, String a) {
        int x = col(de), y = col(a); String q = limpia(dicho);
        if (x < 0 || y < 0 || q.isEmpty()) return "";
        for (String[] f : TODAS) if (limpia(f[x]).equals(q)) return f[y];
        return "";
    }
    static boolean trae(String id) { return col(id) > 0; }
    private Frases() { }
}
