import type { Filters } from "./filters";
import type { Movie } from "./movies";

interface DemoMovie extends Movie {
  genres: number[];
  minutes: number;
  year: number;
  language: string;
  rating: number;
  regions: string[];
}

// Stable IDs keep saved votes and matches valid across emulator restarts.
function film(
  movieId: number, title: string, overview: string, genres: number[],
  minutes: number, year: number, language: string, rating: number, regions: string[],
): DemoMovie {
  return {movieId, title, overview, posterPath: null, genres, minutes, year, language, rating, regions};
}

const fr = ["FR"];
const kr = ["KR"];
const both = ["FR", "KR"];

const films = [
  film(1, "Le Dernier Tram", "Deux amis ratent le dernier tram et traversent la ville à pied.", [35,18,10749], 95, 2024, "fr", 7.1, fr),
  film(2, "La Carte des étoiles", "Une astronome retrouve une carte annotée dans son observatoire.", [878,28], 118, 2025, "ko", 8.2, both),
  film(3, "Le Quai du matin", "Une photographe retrouve son frère sur le quai d’une petite gare.", [18,27,10749], 105, 2023, "fr", 7.5, fr),
  film(4, "Signal de nuit", "Une équipe de radio intercepte un signal venu de l’espace.", [878,27,28], 110, 2024, "ko", 7.8, kr),
  film(5, "Marée de verre", "Une plongeuse repère une serre engloutie sous un port industriel.", [12,9648], 108, 2020, "fr", 7.4, both),
  film(6, "Le Choix du souffleur", "À la première d'une pièce, le souffleur reconnaît sa propre histoire.", [18,35], 102, 2018, "it", 7.2, fr),
  film(7, "Appartement 404", "Une coursière cherche un appartement qui change d'étage à chaque visite.", [14,9648], 94, 2022, "ko", 8.1, both),
  film(8, "Lettres au gardien", "Un gardien de phare répond aux lettres que la mer dépose sur son île.", [10749,14], 91, 2017, "es", 7.0, both),
  film(9, "Corde raide", "Une funambule prépare une traversée entre deux usines destinées à fermer.", [99], 81, 2015, "fr", 7.6, fr),
  film(10, "Les Toits d'argile", "Un apprenti couvreur découvre les dessins laissés par trois générations d'artisans.", [16,10751], 84, 2019, "ja", 7.9, both),
  film(11, "Un train pour Saebyuk", "Deux sœurs négocient la traversée de leur village avant l'arrivée d'un train sans conducteur.", [28,53], 103, 2022, "ko", 7.3, kr),
  film(12, "L'Accord du dimanche", "Un accordeur malentendant forme un duo avec la pianiste de son immeuble.", [10402,10749], 98, 2021, "fr", 7.5, both),
  film(13, "Sept fenêtres", "Les habitants d'une cour témoignent du même cambriolage avec sept versions incompatibles.", [80,9648], 113, 2016, "de", 7.2, fr),
  film(14, "Piste de sel", "Une éleveuse conduit ses chevaux à travers un désert où les points d'eau disparaissent.", [37,12], 111, 2018, "es", 7.7, both),
  film(15, "Les Gants jaunes", "Un concierge découvre les entraînements secrets de l'équipe de boxe de sa rue.", [18,28], 96, 2020, "en", 6.9, both),
  film(16, "Éclipse sur la jetée", "Au moment de l'éclipse, les ombres des pêcheurs restent sur la jetée.", [27,14], 89, 2023, "ko", 7.4, kr),
  film(17, "Le Cahier du tailleur", "En 1918, un tailleur reconstitue la liste des disparus grâce à ses carnets de mesures.", [36,10752], 117, 2014, "fr", 8.0, fr),
  film(18, "Au-delà du lac", "Un facteur et son chien doivent livrer une lettre avant que la glace fonde.", [12,10751], 88, 2019, "sv", 7.1, both),
  film(19, "Contretemps", "Deux batteurs concurrents sont engagés pour le même mariage.", [35,10402], 92, 2021, "en", 6.8, kr),
  film(20, "Les Veilleurs du pont", "Une cinéaste suit les ouvriers qui réparent un pont suspendu uniquement la nuit.", [99], 79, 2018, "pt", 7.5, both),
  film(21, "Archive zéro", "Une archiviste découvre un dossier à son nom daté de trente ans plus tard.", [878,53], 107, 2023, "de", 7.8, both),
  film(22, "Le Goût des prunes", "Trois cousins héritent d'une épicerie et d'une recette dont il manque le dernier ingrédient.", [10751,35], 101, 2020, "ja", 7.2, kr),
  film(23, "Route des lanternes", "Une conductrice d'autocar prend en charge la seule passagère d'une ligne condamnée.", [18,10749], 104, 2017, "zh", 7.6, both),
  film(24, "La Pièce manquante", "La restauration d'une mosaïque révèle l'emplacement d'une ville sous un musée.", [12,36], 115, 2016, "it", 7.3, fr),
  film(25, "L'Horloge des roseaux", "Un jeune héron apprend à mesurer les saisons pour retrouver sa colonie.", [16,10751], 76, 2022, "fr", 7.4, both),
  film(26, "Hangar neuf", "Une mécanicienne reconnaît un avion disparu dans un hangar fraîchement repeint.", [28,9648], 102, 2019, "en", 7.0, kr),
  film(27, "Le Banc d'en face", "Une joueuse d'échecs prend sa retraite et découvre les parties improvisées du quartier.", [18], 97, 2015, "pl", 7.6, both),
  film(28, "L'Encre et le givre", "Un imprimeur clandestin doit fabriquer une édition entière avant l'aube.", [36,53], 109, 2018, "de", 8.0, fr),
  film(29, "Salle des échos", "Un ingénieur du son capte une conversation ancienne dans un théâtre promis à la démolition.", [27,9648], 93, 2021, "fr", 7.1, both),
  film(30, "Les Vélos du fleuve", "Des lycéens entreprennent de rouvrir à vélo le chemin de halage de leur enfance.", [99,12], 85, 2020, "ko", 7.3, kr),
  film(31, "Dernière livraison", "Un livreur doit traverser la ville avec une pièce indispensable à une opération.", [28,53], 92, 2024, "es", 7.5, both),
  film(32, "La Nuit du tisserand", "Les motifs d'un tapis inachevé permettent à une enfant de visiter les rêves de sa famille.", [16,14], 86, 2019, "fa", 8.1, fr),
  film(33, "Fenêtre sur courants", "Une océanographe perd une bouée de recherche et suit ses signaux jusqu'à une île oubliée.", [12,18], 112, 2020, "en", 7.2, both),
  film(34, "Fragments d'opéra", "Les chanteurs d'une troupe répètent un opéra avec des partitions dépareillées.", [10402,35], 107, 2016, "it", 7.1, fr),
  film(35, "À huit clos", "Huit voisins tirés au sort doivent s'accorder sur le sort d'un jardin commun.", [35,10770], 89, 2021, "fr", 6.8, kr),
  film(36, "Carbone bleu", "Une contrebandière de batteries découvre que sa cargaison entretient une ville sous-marine.", [878,28], 119, 2023, "ko", 7.7, both),
  film(37, "Retour des cigales", "Une violoniste rentre au village jouer le concert promis vingt ans plus tôt.", [10402,18], 103, 2018, "el", 7.4, fr),
  film(38, "Maison des marées", "Deux familles occupent la même maison entre marée haute et marée basse.", [14,10749], 99, 2022, "en", 7.0, both),
  film(39, "Le Cahier du puits", "Un shérif à la retraite enquête sur des reventes d'eau dans une ville minière.", [37,80], 114, 2017, "en", 7.2, both),
  film(40, "Les Mains du glacier", "Une guide accompagne son père sur le glacier qu'il cartographie depuis quarante ans.", [99], 82, 2020, "de", 7.8, fr),
  film(41, "Frontière de craie", "Deux institutrices font passer leurs élèves de l'autre côté d'une frontière déplacée.", [10752,18], 121, 2016, "pl", 8.2, both),
  film(42, "Le Bal des grues", "Une grue de chantier se lie d'amitié avec les oiseaux migrateurs d'un port.", [16,10751], 78, 2021, "ko", 7.2, kr),
  film(43, "Les Bons Numéros", "Une standardiste annonce par erreur à tout un village qu'il a gagné à la loterie.", [35], 103, 2018, "es", 6.9, fr),
  film(44, "Trajectoire basse", "Une pilote de vaisseau doit naviguer à vue entre les ruines d'une station orbitale.", [878,12], 116, 2023, "en", 7.5, both),
  film(45, "Piano en transit", "Un déménageur transporte le même piano d'une adresse à l'autre sans jamais rencontrer son propriétaire.", [18,9648], 95, 2019, "fr", 7.3, both),
  film(46, "La Couronne de buis", "L'apprentie d'une herboriste doit choisir le remède qui préservera le royaume de l'hiver.", [14,12], 110, 2017, "de", 7.4, fr),
  film(47, "Sous la bâche", "Un restaurateur de tableaux met au jour un réseau de faux portraits de famille.", [80,53], 105, 2020, "it", 7.7, both),
  film(48, "Étage fantôme", "Dans un hôpital désert, l'ascenseur s'ouvre chaque soir sur un service différent.", [27], 90, 2022, "ja", 7.2, kr),
  film(49, "Le Sel du tango", "Deux anciennes partenaires reprennent ensemble la dernière tournée de leur orchestre.", [10402,10749], 102, 2015, "es", 7.5, both),
  film(50, "Une coupe pour deux", "Deux barbiers rivaux partagent un fauteuil pendant les travaux de leur rue.", [35,10770], 94, 2019, "fr", 6.8, kr),
  film(51, "Traversée des songes", "Un enfant insomniaque part à la recherche du train qui emporte les rêves.", [16,14], 82, 2021, "ja", 8.0, both),
  film(52, "Les Graines du grenier", "Une botaniste fait germer des semences gardées dans le grenier de son école.", [99], 77, 2018, "fr", 7.3, fr),
  film(53, "Pluie d'étincelles", "Une artificière enquête sur un feu d'artifice tiré sans équipe au sol.", [53,80], 106, 2022, "ko", 7.4, both),
  film(54, "Le Sentier rouge", "Un éclaireur revient sur ses pas pour guider la caravane qu'il a autrefois abandonnée.", [37,12], 115, 2014, "en", 7.7, fr),
  film(55, "Les Clés du dortoir", "Une surveillante relit les lettres cachées derrière les casiers d'un pensionnat.", [18,36], 109, 2017, "pt", 7.5, both),
  film(56, "Écume électrique", "Un réparateur de robots sauve un automate emporté par la tempête.", [878,10751], 91, 2023, "ko", 7.2, kr),
  film(57, "Trois tables pour deux", "Un chef sert sans le savoir le même couple à trois étapes de sa vie.", [10749,14], 96, 2021, "it", 7.0, both),
  film(58, "Dans la soute", "Un maître-chien entend des appels dans la cale scellée d'un ferry.", [27,53], 88, 2018, "sv", 7.1, fr),
  film(59, "Points de fuite", "Des dessinatrices de tribunal confrontent leurs carnets autour d'un procès célèbre.", [99,80], 84, 2020, "en", 7.6, both),
  film(60, "Le Village des lucioles", "Une fratrie suit des lucioles pour rallumer le moulin du village.", [16,10751], 80, 2019, "hi", 7.4, kr),
  film(61, "Le Violon du bac", "Deux inconnus montent un concert improvisé sur un ferry immobilisé.", [10402,10749], 98, 2016, "fr", 7.2, both),
  film(62, "Un hiver à l'antenne", "Une petite station de radio relie les familles séparées par une frontière militaire.", [10752,36], 118, 2015, "ko", 8.1, kr),
  film(63, "La Ligne blanche", "Un conducteur d'ambulance emprunte une route que les cartes effacent à mesure qu'il avance.", [53,14], 97, 2022, "es", 7.3, both),
  film(64, "Un billet sans place", "Deux voyageurs munis du même billet doivent convaincre un contrôleur mélomane.", [35,10770], 87, 2018, "it", 6.9, kr),
  film(65, "L'Atelier du nord", "Une apprentie verrière tente de reproduire la couleur des aurores polaires.", [18], 101, 2020, "no", 7.4, fr),
  film(66, "Le Dernier Étalage", "À la fermeture d'un grand magasin, ses mannequins commencent à reconnaître les clients.", [27,9648], 93, 2023, "ja", 7.0, both),
  film(67, "Quatre tours de piste", "Une équipe de coureuses monte une compétition dans un vélodrome abandonné.", [99], 86, 2017, "es", 7.6, fr),
  film(68, "En terrain vague", "Deux jardiniers rivaux se retrouvent à gérer ensemble la même parcelle.", [35,18], 104, 2019, "fr", 7.1, both),
  film(69, "Poussière d'orbite", "Une équipe de nettoyage spatial récupère une capsule avec une graine encore vivante.", [878,12], 112, 2021, "en", 7.8, both),
  film(70, "La Reine de papier", "Une figurine d'origami cherche son royaume dans une bibliothèque inondée.", [16,14], 79, 2022, "ja", 7.9, kr),
  film(71, "Cent pas vers l'est", "Une éclaireuse et un déserteur suivent la même piste pour des raisons opposées.", [37,18], 111, 2016, "en", 7.3, fr),
  film(72, "Le Luthier de la gare", "Un luthier répare gratuitement les instruments des voyageurs en échange d'une chanson.", [10402,99], 83, 2018, "fr", 7.5, both),
  film(73, "Le Parfum des affiches", "Une colleuse d'affiches retrouve une amie à travers de mystérieux messages imprimés.", [10749,9648], 94, 2020, "ko", 7.4, kr),
  film(74, "Les Portes du jardin", "Une paysagiste hérite d'un parc dont les allées mènent à différentes époques.", [14,36], 113, 2017, "en", 7.3, both),
  film(75, "Rendez-vous en cabine", "Une réalisatrice tourne un film entier dans un photomaton loué pour le week-end.", [35,10402], 89, 2021, "de", 6.8, kr),
  film(76, "Sur la banquise", "Un équipage de secours escorte le dernier bateau postal avant le gel.", [12,28], 108, 2019, "fi", 7.7, both),
  film(77, "Négatif double", "Un photographe judiciaire découvre la même silhouette sur deux scènes éloignées.", [80,9648], 105, 2016, "fr", 7.6, fr),
  film(78, "Le Grenier de septembre", "Une lycéenne transmet les recettes de sa grand-mère à ses camarades de classe.", [10751,18], 95, 2020, "ko", 7.2, both),
  film(79, "Un chœur sous la pluie", "Une chorale ambulante accompagne une procession malgré la disparition de son chef.", [10402,35], 104, 2018, "pt", 7.1, fr),
  film(80, "Les Sillons du silence", "Une archéologue reconstitue la vie d'un village à partir de ses derniers disques.", [99,36], 87, 2015, "el", 7.7, both),
  film(81, "Refuge 31", "Trois alpinistes trouvent un refuge où la nuit dure une heure de plus à chaque réveil.", [27,878], 96, 2022, "it", 7.5, both),
  film(82, "La Vendeuse de nuages", "Une enfant recueille la pluie dans des bouteilles pour sauver la fête de son quartier.", [16,10751], 77, 2021, "zh", 7.3, kr),
  film(83, "Brigade des estampes", "Une graveuse aide un inspecteur à retrouver la planche d'un faux timbre.", [80,36], 103, 2018, "fr", 7.2, both),
  film(84, "Le Danseur de l'aube", "Un boulanger répète un ballet entre les fournées pour une audition décisive.", [10402,18], 99, 2020, "es", 7.4, fr),
  film(85, "Patrouille des dunes", "Après une tempête, deux mécaniciennes doivent réparer un relais de secours isolé.", [28,12], 107, 2023, "ar", 7.3, both),
  film(86, "Deux chaises à louer", "Des voisins montent une agence de rencontres sur le palier de leur immeuble.", [35,10749], 97, 2019, "ko", 7.0, kr),
  film(87, "Les Ombres du silo", "Une technicienne suit l'ombre d'une silhouette au fond d'un silo condamné.", [27,53], 91, 2017, "en", 7.1, both),
  film(88, "Le Nom du ruisseau", "Deux cartographes de générations différentes redessinent ensemble une vallée.", [99], 82, 2016, "fr", 7.6, fr),
  film(89, "Bleu outremer", "Un mousse cherche comment restituer une cargaison de pigments volés.", [12,36], 114, 2019, "nl", 7.3, both),
  film(90, "Mémoires de nacre", "Des coquillages conservent les voix des habitants d'une île évacuée.", [14,18], 101, 2021, "ja", 7.9, kr),
  film(91, "Le Pari des hirondelles", "Deux pilotes de courrier s'affrontent pour desservir une vallée oubliée.", [28,10749], 106, 2018, "en", 7.2, both),
  film(92, "Mardi sans gravité", "Le mardi, le mobilier d'un immeuble quitte le sol pendant quelques minutes.", [35,878], 104, 2022, "fr", 7.3, both),
  film(93, "La Ville des bobines", "Des enfants construisent un cinéma mécanique pour une voisine qui perd la vue.", [16,10751], 84, 2020, "it", 7.8, fr),
  film(94, "Cinq kilomètres de laine", "Une bergère filme la transhumance de son troupeau à travers la périphérie d'une ville.", [99], 78, 2017, "es", 7.4, both),
  film(95, "Le Guichet de minuit", "Une banquière reçoit chaque nuit le dépôt d'une cliente morte depuis trente ans.", [27,80], 93, 2023, "ko", 7.2, kr),
  film(96, "Un nom sur le mur", "Une maçonne retrouve les noms d'un réseau de résistants sous le plâtre d'une école.", [36,10752], 119, 2016, "fr", 8.1, fr),
  film(97, "Les Voiles du quartier", "Une équipe de voisins construit un petit bateau sur le toit de son immeuble.", [10751,35], 103, 2019, "en", 7.0, both),
  film(98, "Le Huitième Wagon", "Une voyageuse reconnaît le même inconnu sur toutes les photographies du wagon-restaurant.", [9648,53], 106, 2021, "de", 7.6, both),
  film(99, "Lisière magnétique", "Une garde forestière s'oriente dans une forêt où toutes les boussoles se dérèglent.", [878,12], 109, 2022, "ko", 7.5, kr),
  film(100, "Une nuit à la digue", "Une ingénieure et un musicien gardent ensemble une digue menacée par la tempête.", [18,10749], 102, 2020, "fr", 7.4, both),
];

export function demoHasProvider(movieId: number, region: string): boolean {
  return films.some(movie => movie.movieId === movieId && movie.regions.includes(region));
}

export function demoSelection(filters: Filters, excluded: Set<number>, limit: number): Movie[] {
  return films.filter(movie =>
    !excluded.has(movie.movieId) &&
    (!filters.genres.length || filters.genres.some(genre => movie.genres.includes(genre))) &&
    (filters.maxMinutes === null || movie.minutes <= filters.maxMinutes) &&
    (filters.yearFrom === null || movie.year >= filters.yearFrom) &&
    (!filters.originalLanguage || movie.language === filters.originalLanguage) &&
    (filters.minRating === null || movie.rating >= filters.minRating) &&
    (!filters.providers.length || (filters.providers.includes(1) && movie.regions.includes(filters.region)))
  ).slice(0, limit).map(({movieId, title, overview, posterPath}) => ({movieId, title, overview, posterPath}));
}
