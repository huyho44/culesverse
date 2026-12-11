/**
 * The daily quiz question bank (change log D-06 / A-13): 60 real questions and the function that
 * loads them. Used by prisma/seed.ts (development) and prisma/load-quiz-bank.ts (production).
 */
import { QuizDifficulty } from '@prisma/client';
import type { PrismaClient } from '@prisma/client';

type BankEntry = [
  difficulty: QuizDifficulty,
  topic: string,
  prompt: string,
  correct: string,
  wrong: [string, string, string],
  explanation: string,
];

const E = QuizDifficulty.EASY;
const M = QuizDifficulty.MEDIUM;
const H = QuizDifficulty.HARD;

/**
 * 60 real questions about the club (20 easy, 25 medium, 15 hard): enough for 12 days before
 * a question comes back. The correct answer is listed first here; the API never reveals
 * which one it is before the attempt, and the app shows options in a mixed order.
 */
export const QUIZ_BANK: BankEntry[] = [
  // ----- easy -----
  [
    E,
    'founding',
    'In which year was FC Barcelona founded?',
    '1899',
    ['1902', '1910', '1922'],
    'The club was founded on 29 November 1899.',
  ],
  [
    E,
    'founding',
    'Who founded FC Barcelona?',
    'Joan Gamper',
    ['Johan Cruyff', 'Ladislao Kubala', 'Josep Suñol'],
    'Joan (Hans) Gamper placed an advert in the newspaper Los Deportes asking for players to form a club.',
  ],
  [
    E,
    'founding',
    'Which country was Joan Gamper from?',
    'Switzerland',
    ['England', 'Germany', 'France'],
    'Gamper was a Swiss businessman and footballer who settled in Barcelona.',
  ],
  [
    E,
    'identity',
    'What is the club’s famous motto?',
    'Més que un club',
    ['Força i coratge', 'Sempre endavant', 'Junts fins al final'],
    '"More than a club" sums up the club’s social and cultural role in Catalonia.',
  ],
  [
    E,
    'identity',
    'What are Barça’s traditional colours?',
    'Blue and garnet',
    ['Red and white', 'Blue and white', 'Yellow and red'],
    'The blue and garnet stripes give the club its nickname, Blaugrana.',
  ],
  [
    E,
    'identity',
    'What is the name of the club’s official anthem?',
    'Cant del Barça',
    ['Els Segadors', 'L’Estaca', 'Himne de Montjuïc'],
    'The Cant del Barça was first sung at Camp Nou in 1974, for the club’s 75th anniversary.',
  ],
  [
    E,
    'identity',
    'What are Barça supporters traditionally called?',
    'Culés',
    ['Merengues', 'Colchoneros', 'Pericos'],
    'Culés (culers in Catalan) is the classic nickname of Barça fans.',
  ],
  [
    E,
    'academy',
    'What is the name of Barça’s youth academy?',
    'La Masia',
    ['La Fábrica', 'Lezama', 'Zubieta'],
    'La Masia, named after an old farmhouse next to Camp Nou, trained Xavi, Iniesta, Messi and many more.',
  ],
  [
    E,
    'rivals',
    'What is the match between Barça and Real Madrid called?',
    'El Clásico',
    ['El Gran Derbi', 'Derbi del Sur', 'Derbi barceloní'],
    'El Clásico is one of the most watched club matches in the world.',
  ],
  [
    E,
    'rivals',
    'Which club is Barça’s rival in the city derby?',
    'RCD Espanyol',
    ['Girona FC', 'CE Sabadell', 'Valencia CF'],
    'Barça against Espanyol is the derbi barceloní.',
  ],
  [
    E,
    'legends',
    'Who is the top goalscorer in the club’s history?',
    'Lionel Messi',
    ['César Rodríguez', 'Luis Suárez', 'László Kubala'],
    'Messi scored 672 official goals for Barça between 2004 and 2021.',
  ],
  [
    E,
    'legends',
    'Which shirt number did Lionel Messi wear for most of his Barça career?',
    '10',
    ['19', '30', '9'],
    'Messi started with 30 and 19, then wore the number 10 from 2008 until 2021.',
  ],
  [
    E,
    'legends',
    'Which Dutch star joined Barça from Ajax in 1973?',
    'Johan Cruyff',
    ['Marco van Basten', 'Ronald Koeman', 'Johan Neeskens'],
    'Cruyff arrived in 1973 and helped Barça win La Liga in his first season.',
  ],
  [
    E,
    'legends',
    'Which country did striker Samuel Eto’o play for?',
    'Cameroon',
    ['Nigeria', 'Ivory Coast', 'Senegal'],
    'Eto’o scored in the 2006 and 2009 Champions League finals for Barça.',
  ],
  [
    E,
    'coaches',
    'Who coached Barça during the 2009 sextuple?',
    'Pep Guardiola',
    ['Frank Rijkaard', 'Luis Enrique', 'Tito Vilanova'],
    'In 2009 Guardiola’s team won all six competitions it played.',
  ],
  [
    E,
    'coaches',
    'In which year did Barça win the sextuple?',
    '2009',
    ['2006', '2011', '2015'],
    'La Liga, Copa del Rey, Champions League, both Super Cups and the Club World Cup, all in 2009.',
  ],
  [
    E,
    'coaches',
    'Who coached Barça to the 2015 treble?',
    'Luis Enrique',
    ['Pep Guardiola', 'Ernesto Valverde', 'Gerardo Martino'],
    'Luis Enrique won La Liga, the Copa del Rey and the Champions League in 2014–15.',
  ],
  [
    E,
    'coaches',
    'Which German coach took charge of Barça in 2024?',
    'Hansi Flick',
    ['Jürgen Klopp', 'Thomas Tuchel', 'Julian Nagelsmann'],
    'Flick, who won the treble with Bayern in 2020, was appointed in May 2024.',
  ],
  [
    E,
    'players',
    'Which forward completed the famous "MSN" with Messi and Suárez?',
    'Neymar',
    ['Pedro', 'Antoine Griezmann', 'Ousmane Dembélé'],
    'Messi, Suárez and Neymar led the attack of the 2015 treble team.',
  ],
  [
    E,
    'players',
    'From which club did Robert Lewandowski join Barça in 2022?',
    'Bayern München',
    ['Borussia Dortmund', 'Lech Poznań', 'Juventus'],
    'Lewandowski moved from Bayern in the summer of 2022 and was La Liga’s top scorer that season.',
  ],

  // ----- medium -----
  [
    M,
    'stadium',
    'In which year did Camp Nou open?',
    '1957',
    ['1922', '1972', '1982'],
    'Camp Nou was inaugurated on 24 September 1957.',
  ],
  [
    M,
    'stadium',
    'What was Barça’s stadium before Camp Nou?',
    'Les Corts',
    ['Montjuïc', 'Camp de la Indústria', 'Sarrià'],
    'Barça played at Les Corts from 1922 until Camp Nou opened in 1957.',
  ],
  [
    M,
    'stadium',
    'Where did Barça play home games while Camp Nou was rebuilt from 2023?',
    'Estadi Olímpic Lluís Companys',
    ['RCDE Stadium', 'Estadi Johan Cruyff', 'Mestalla'],
    'The Olympic stadium on Montjuïc hosted Barça while Camp Nou was being renovated.',
  ],
  [
    M,
    'legends',
    'Which Hungarian star’s popularity led the club to build Camp Nou?',
    'László Kubala',
    ['Ferenc Puskás', 'Sándor Kocsis', 'Zoltán Czibor'],
    'So many fans came to see Kubala that Les Corts became too small.',
  ],
  [
    M,
    'europe',
    'How many European Cups / Champions Leagues has Barça won?',
    '5',
    ['3', '4', '6'],
    'Barça won in 1992, 2006, 2009, 2011 and 2015.',
  ],
  [
    M,
    'europe',
    'At which stadium did Barça win their first European Cup in 1992?',
    'Wembley',
    ['San Siro', 'Stade de France', 'Olympiastadion'],
    'Barça beat Sampdoria 1–0 after extra time at Wembley.',
  ],
  [
    M,
    'europe',
    'Who scored the winning goal in the 1992 European Cup final?',
    'Ronald Koeman',
    ['Hristo Stoichkov', 'Michael Laudrup', 'Pep Guardiola'],
    'Koeman’s free kick in extra time beat Sampdoria.',
  ],
  [
    M,
    'coaches',
    'Who coached the famous "Dream Team" of the early 1990s?',
    'Johan Cruyff',
    ['Louis van Gaal', 'Bobby Robson', 'Terry Venables'],
    'Cruyff’s Dream Team won four Liga titles in a row (1991–1994) and the 1992 European Cup.',
  ],
  [
    M,
    'europe',
    'Which club did Barça beat in the 2006 Champions League final?',
    'Arsenal',
    ['AC Milan', 'Chelsea', 'Juventus'],
    'Barça came from behind to win 2–1 in Paris.',
  ],
  [
    M,
    'europe',
    'In which city did Barça win the 2009 Champions League final?',
    'Rome',
    ['Madrid', 'Athens', 'London'],
    'Barça beat Manchester United 2–0 at the Stadio Olimpico.',
  ],
  [
    M,
    'europe',
    'Who scored Barça’s second goal, a header, in the 2009 final?',
    'Lionel Messi',
    ['Thierry Henry', 'Samuel Eto’o', 'Xavi Hernández'],
    'Messi rose above Rio Ferdinand to head in Xavi’s cross.',
  ],
  [
    M,
    'europe',
    'Which club did Barça beat in the 2015 Champions League final?',
    'Juventus',
    ['Bayern München', 'Real Madrid', 'Manchester City'],
    'Barça won 3–1 in Berlin to complete their second treble.',
  ],
  [
    M,
    'europe',
    'At which stadium did Iniesta score the late equaliser in the 2009 semi-final?',
    'Stamford Bridge',
    ['Anfield', 'Old Trafford', 'Emirates Stadium'],
    'His stoppage-time strike against Chelsea sent Barça to the Rome final.',
  ],
  [
    M,
    'europe',
    'Who scored the last-minute winner in the 6–1 comeback against PSG in 2017?',
    'Sergi Roberto',
    ['Neymar', 'Lionel Messi', 'Luis Suárez'],
    'Sergi Roberto’s goal in the 95th minute completed the "remontada".',
  ],
  [
    M,
    'europe',
    'In which two seasons did Barça win the treble?',
    '2008–09 and 2014–15',
    ['2005–06 and 2010–11', '2008–09 and 2010–11', '1991–92 and 2014–15'],
    'League, cup and Champions League together: under Guardiola, then under Luis Enrique.',
  ],
  [
    M,
    'legends',
    'Who has played the most official matches for Barça?',
    'Lionel Messi',
    ['Xavi Hernández', 'Andrés Iniesta', 'Sergio Busquets'],
    'Messi played 778 matches; Xavi is second with 767.',
  ],
  [
    M,
    'legends',
    'Which long-haired defender captained Barça for most of the Guardiola era?',
    'Carles Puyol',
    ['Gerard Piqué', 'Rafael Márquez', 'Eric Abidal'],
    'Puyol, a La Masia graduate, was club captain from 2004 to 2014.',
  ],
  [
    M,
    'legends',
    'From which club did Ronaldinho join Barça in 2003?',
    'Paris Saint-Germain',
    ['Grêmio', 'AC Milan', 'Flamengo'],
    'Ronaldinho’s arrival from PSG started a new successful era.',
  ],
  [
    M,
    'legends',
    'Which Barça player won the Ballon d’Or in 1999?',
    'Rivaldo',
    ['Luís Figo', 'Patrick Kluivert', 'Ronaldo'],
    'Rivaldo won the award after leading Barça to the 1998–99 league title.',
  ],
  [
    M,
    'players',
    'From which club did Luis Suárez join Barça in 2014?',
    'Liverpool',
    ['Ajax', 'Atlético Madrid', 'Nacional'],
    'Suárez moved from Liverpool and formed the MSN with Messi and Neymar.',
  ],
  [
    M,
    'players',
    'From which club did Pedri join Barça in 2020?',
    'UD Las Palmas',
    ['CD Tenerife', 'Real Betis', 'Valencia CF'],
    'Pedri came from his home island club, Las Palmas.',
  ],
  [
    M,
    'players',
    'Which Barça midfielder won the Golden Boy award in 2022?',
    'Gavi',
    ['Pedri', 'Fermín López', 'Ansu Fati'],
    'The Golden Boy goes to the best young player in Europe; Pedri had won it in 2021.',
  ],
  [
    M,
    'coaches',
    'Which former Barça midfielder coached the team from 2021 to 2024?',
    'Xavi Hernández',
    ['Andrés Iniesta', 'Sergio Busquets', 'Cesc Fàbregas'],
    'Xavi returned as coach in November 2021 and won La Liga in 2022–23.',
  ],
  [
    M,
    'femeni',
    'Which Barça Femení captain won the Ballon d’Or in 2021 and 2022?',
    'Alexia Putellas',
    ['Aitana Bonmatí', 'Jennifer Hermoso', 'Mapi León'],
    'Alexia won the Ballon d’Or Féminin two years in a row.',
  ],
  [
    M,
    'femeni',
    'How many Women’s Champions League titles did Barça Femení win between 2021 and 2024?',
    '3',
    ['1', '2', '4'],
    'They won in 2021, 2023 and 2024.',
  ],

  // ----- hard -----
  [
    H,
    'trophies',
    'Barça won the very first La Liga. In which season was it?',
    '1928–29',
    ['1929–30', '1931–32', '1945–46'],
    'Barça were the first champions when La Liga started in 1929.',
  ],
  [
    H,
    'trophies',
    'What was Barça’s first European trophy, won in 1958?',
    'Inter-Cities Fairs Cup',
    ['European Cup', 'Cup Winners’ Cup', 'Latin Cup'],
    'Barça beat a London XI in the final of the first Fairs Cup (1955–58).',
  ],
  [
    H,
    'trophies',
    'How many European Cup Winners’ Cups has Barça won?',
    '4',
    ['2', '3', '5'],
    'In 1979, 1982, 1989 and 1997, more than any other club.',
  ],
  [
    H,
    'trophies',
    'How many trophies did Pep Guardiola win as Barça coach (2008–2012)?',
    '14',
    ['10', '12', '16'],
    'Guardiola won 14 of the 19 competitions his team played.',
  ],
  [
    H,
    'identity',
    'At which early ground did fans sitting on the wall give rise to the nickname "culé"?',
    'Camp de la Indústria',
    ['Les Corts', 'Camp Nou', 'Camp de la Bonanova'],
    'From the street people saw a row of backsides ("cul" in Catalan) on the wall of the small Indústria ground.',
  ],
  [
    H,
    'europe',
    'Which defender scored the winning goal in the 2006 Champions League final?',
    'Juliano Belletti',
    ['Carles Puyol', 'Rafael Márquez', 'Oleguer'],
    'Belletti, on as a substitute, scored the 2–1 in the 81st minute.',
  ],
  [
    H,
    'europe',
    'Who scored Barça’s third goal in the 2011 final at Wembley?',
    'David Villa',
    ['Pedro', 'Lionel Messi', 'Xavi Hernández'],
    'After Pedro and Messi, Villa curled in a superb shot to make it 3–1 against Manchester United.',
  ],
  [
    H,
    'europe',
    'Who opened the scoring after four minutes in the 2015 final?',
    'Ivan Rakitić',
    ['Neymar', 'Luis Suárez', 'Andrés Iniesta'],
    'Rakitić finished Iniesta’s pass early on in Berlin.',
  ],
  [
    H,
    'europe',
    'Barça Femení won their first Champions League in 2021 by beating which club 4–0?',
    'Chelsea',
    ['Olympique Lyonnais', 'VfL Wolfsburg', 'Arsenal'],
    'The final in Gothenburg was decided in the first half.',
  ],
  [
    H,
    'clasico',
    'By what score did Barça win at the Bernabéu in May 2009?',
    '2–6',
    ['1–5', '0–4', '2–5'],
    'One of the most famous Clásicos, on the way to the sextuple.',
  ],
  [
    H,
    'clasico',
    'By what score did Barça beat Real Madrid at Camp Nou in November 2010?',
    '5–0',
    ['4–0', '6–2', '3–0'],
    'Guardiola’s team beat Mourinho’s Madrid 5–0 on 29 November 2010.',
  ],
  [
    H,
    'legends',
    'In which season did Ronaldo Nazário play for Barça?',
    '1996–97',
    ['1994–95', '1998–99', '2001–02'],
    'In his only season he scored 47 goals in all competitions.',
  ],
  [
    H,
    'legends',
    'In which year did Diego Maradona join Barça from Boca Juniors?',
    '1982',
    ['1978', '1986', '1990'],
    'Maradona arrived in 1982 for a world-record fee and left for Napoli in 1984.',
  ],
  [
    H,
    'legends',
    'Which Barça forward won the Ballon d’Or in 1994?',
    'Hristo Stoichkov',
    ['Romário', 'Michael Laudrup', 'Txiki Begiristain'],
    'The Bulgarian won it after a superb season with the Dream Team and the World Cup.',
  ],
  [
    H,
    'academy',
    'From which Argentine club did a young Lionel Messi come to La Masia?',
    'Newell’s Old Boys',
    ['River Plate', 'Boca Juniors', 'Rosario Central'],
    'Messi grew up in Rosario playing for Newell’s youth teams before moving to Barcelona in 2000.',
  ],
];

/** What a load did: questions added, and questions skipped because the bank already has them. */
export type QuizBankLoadResult = { added: number; skipped: number };

/**
 * Adds every question of QUIZ_BANK that the bank does not have yet. A question already there
 * (same prompt) is skipped and never changed, so an administrator's edits are kept and running
 * it again adds nothing. Each question is created with its options in one statement, so a failure
 * never leaves a question without options. With [dryRun] nothing is written.
 */
export async function loadQuizBank(
  prisma: PrismaClient,
  adminId: string,
  dryRun = false,
): Promise<QuizBankLoadResult> {
  const existing = await prisma.quizBankQuestion.findMany({
    select: { prompt: true },
  });
  const known = new Set(existing.map((q) => q.prompt));
  const result: QuizBankLoadResult = { added: 0, skipped: 0 };

  for (const [
    difficulty,
    topic,
    prompt,
    correct,
    wrong,
    explanation,
  ] of QUIZ_BANK) {
    if (known.has(prompt)) {
      result.skipped++;
      continue;
    }
    if (!dryRun) {
      await prisma.quizBankQuestion.create({
        data: {
          difficulty,
          topic,
          prompt,
          explanation,
          createdById: adminId,
          options: {
            create: [correct, ...wrong].map((label, i) => ({
              label,
              isCorrect: i === 0,
              sortOrder: i + 1,
            })),
          },
        },
      });
    }
    known.add(prompt);
    result.added++;
  }
  return result;
}
