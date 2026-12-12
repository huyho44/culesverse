/**
 * The club history shown in the app (FR-02, change log A-17): milestones, trophies and legends,
 * and the function that loads them. Used by prisma/seed.ts (development) and
 * prisma/load-club-history.ts (production).
 *
 * How the facts were chosen (checked on 2026-12-12):
 * - every entry was read on the page named in its `source`: the club's own history, honours and
 *   player pages on fcbarcelona.com, or Wikipedia where the club gives no exact date;
 * - the texts are our own words, not copies of those pages;
 * - where two pages disagree on a number (older players: friendlies counted or not), the text
 *   leaves the number out or says what it counts;
 * - no pictures: we have no licence for photos of these players and matches.
 */
import { HistoryCategory, PublishStatus } from '@prisma/client';
import type { PrismaClient } from '@prisma/client';

export interface HistorySeed {
  category: HistoryCategory;
  title: string;
  /** What the app shows when there is no exact date: "1973–1978" for a player's years. */
  periodLabel: string;
  /** "YYYY-MM-DD". Milestones and trophies always have one: the API sorts them by it. */
  eventDate: string | null;
  description: string;
  source: string;
}

const CLUB = 'FC Barcelona (fcbarcelona.com)';
const WIKI = 'Wikipedia';

/** A milestone or a trophy: it happened on one day. */
function onDay(
  category: HistoryCategory,
  eventDate: string,
  title: string,
  description: string,
  source: string,
): HistorySeed {
  return {
    category,
    title,
    periodLabel: eventDate.slice(0, 4),
    eventDate,
    description,
    source,
  };
}

const milestone = onDay.bind(null, HistoryCategory.MILESTONE);
const trophy = onDay.bind(null, HistoryCategory.TROPHY);

/** A legendary player: the years at the club instead of a date. */
function legend(
  title: string,
  periodLabel: string,
  description: string,
  source = `${CLUB}, Legendary Players`,
): HistorySeed {
  return {
    category: HistoryCategory.LEGEND,
    title,
    periodLabel,
    eventDate: null,
    description,
    source,
  };
}

export const CLUB_HISTORY: HistorySeed[] = [
  // ----- milestones -----
  milestone(
    '1899-11-29',
    'FC Barcelona is founded',
    'A month after placing an advert in the magazine Los Deportes to find players, the Swiss Joan Gamper meets eleven other men at the Solé gymnasium. Swiss, English, German and Spanish, they found a club that takes the name and the coat of arms of the city.',
    `${CLUB}, 1899–1909. Foundation and survival`,
  ),
  milestone(
    '1909-03-14',
    'A first ground of its own',
    'The ground at Carrer Indústria opens and is home until 1922. Fans on its top row sat with their backs to the street, and what passers-by saw gave supporters the nickname they still use: culers.',
    `${CLUB}, 1909–19. Consolidation at Carrer Indústria`,
  ),
  milestone(
    '1922-05-20',
    'Les Corts opens',
    'The crowds that come to see Samitier, Alcántara and Zamora outgrow the old ground. Les Corts starts with room for 22,000 people and is extended to 60,000 over the years.',
    `${CLUB}, 1919–30. A golden age`,
  ),
  milestone(
    '1936-08-06',
    'President Josep Sunyol is killed',
    'Three weeks into the Civil War, the club’s president, also a member of parliament for a Catalan party, is killed near Madrid by Franco’s troops. The club’s staff form a committee that keeps it alive.',
    `${CLUB}, 1930–39. Struggling against history`,
  ),
  milestone(
    '1957-09-24',
    'Camp Nou opens',
    'With Kubala filling Les Corts every week, the club needs a stadium twice the size. Camp Nou opens on the day of La Mercè, Barcelona’s patron saint, with a 4–2 win over a Warsaw side. Eulogio Martínez scores its first goal.',
    `${CLUB}, 1950–61. The Kubala era`,
  ),
  milestone(
    '1968-01-17',
    '“More than a club”',
    'Accepting the presidency, Narcís de Carreras says that Barcelona is something more than a football club. The idea soon becomes the motto: més que un club.',
    `${CLUB}, 1961–69. A new social dimension`,
  ),
  milestone(
    '1973-08-13',
    'Johan Cruyff signs',
    'Spanish clubs can sign foreign players again, and Barça bring in the best in the world from Ajax. In his first season they win the league after fourteen years without it.',
    `${CLUB}, 1969–78. Cruyff and democracy`,
  ),
  milestone(
    '1974-02-17',
    '0–5 at the Bernabéu',
    'On the way to the 1973–74 title, Cruyff’s Barça beat Real Madrid by five goals in their own stadium, a result fans still talk about.',
    `${CLUB}, 1969–78. Cruyff and democracy`,
  ),
  milestone(
    '1978-05-06',
    'Members choose their president',
    'In the first elections of Spain’s new democracy, all members can vote freely for the president. They elect Josep Lluís Núñez, who stays for 22 years.',
    `${CLUB}, 1978–88. More members, more stars; ${WIKI}, History of FC Barcelona`,
  ),
  milestone(
    '1979-10-20',
    'La Masia becomes a home for young players',
    'The old farmhouse beside Camp Nou is turned into a residence for academy players from outside the city. Guardiola, Xavi, Iniesta and Messi would all come through the academy that takes its name.',
    `${WIKI}, La Masia`,
  ),
  milestone(
    '1999-11-29',
    'One hundred years',
    'A year of events marks the centenary: a party at Camp Nou where Joan Manuel Serrat sings the club’s anthem, and a poster by Antoni Tàpies. In that season the football, basketball, handball and roller hockey teams all win their leagues.',
    `${CLUB}, 1996–2008. Barça reaches its century`,
  ),
  milestone(
    '2006-09-12',
    'UNICEF on the shirt',
    'Barça play with the name of UNICEF on the shirt for the first time, in a 5–0 win over Levski Sofia. Under the agreement it is the club that gives money to the children’s charity.',
    `${CLUB}, 1996–2008. Barça reaches its century`,
  ),
  milestone(
    '2017-03-08',
    'The 6–1 comeback',
    'Beaten 4–0 in Paris, Barça need a miracle in the second leg. Three goals in the last seven minutes, the final one by Sergi Roberto in the 95th, make it 6–1. No team had ever come back from four goals down after a first leg in European competition.',
    'UEFA.com and FC Barcelona (fcbarcelona.com), match reports of Barcelona 6–1 Paris',
  ),
  milestone(
    '2021-08-05',
    'Messi leaves',
    'The club announces that its record scorer will not stay: a new contract was agreed, but it could not be registered under the league’s financial rules. He had been at Barça since he was 13.',
    `${WIKI}, History of FC Barcelona; ${CLUB}, Legendary Players`,
  ),
  milestone(
    '2024-11-29',
    '125 years',
    'The club celebrates its 125th anniversary under the slogan “We want the ball”, in a season when a young team with Lamine Yamal plays just that way.',
    `${CLUB}, 2021–… A new horizon`,
  ),
  milestone(
    '2025-11-22',
    'Back at Camp Nou',
    'After two and a half years away while the stadium is rebuilt, Barça return with a 4–0 win over Athletic Club. The work goes on around them: 45,157 people can attend that day.',
    `${CLUB}, match report; ${WIKI}, Camp Nou`,
  ),

  // ----- trophies -----
  trophy(
    '1910-05-26',
    'The first Spanish Cup',
    'Barça win the Copa del Rey for the first time by coming back to beat Español de Madrid 3–2. The players are met by a crowd at the station when they return home.',
    `${WIKI}, 1910 Copa del Rey; ${CLUB}, 1909–19. Consolidation at Carrer Indústria`,
  ),
  trophy(
    '1929-06-23',
    'The first league champions',
    'Spain’s new national league lasts four and a half months and Barça win it on the last day, two points ahead of Real Madrid. Few celebrate: at the time the Cup matters more.',
    `${CLUB}, 1919–30. A golden age; ${WIKI}, 1929 La Liga`,
  ),
  trophy(
    '1949-07-03',
    'Latin Cup: the first European title',
    'Before the European Cup existed, the champions of Spain, France, Italy and Portugal met in the Latin Cup. Barça win the first edition, 2–1 against Sporting in the final.',
    `${CLUB}, 1939–50. Years of perseverance; RSSSF, Latin Cup`,
  ),
  trophy(
    '1952-06-29',
    'The team of the Five Cups',
    'Beating Nice 1–0 in the Latin Cup final completes the season of Kubala, César and Basora: league, Spanish Cup, Latin Cup, Copa Eva Duarte and Copa Martini Rossi.',
    `${CLUB}, 1950–61. The Kubala era; ${WIKI}, 1952 Latin Cup`,
  ),
  trophy(
    '1958-05-01',
    'The first Fairs Cup',
    'The first Inter-Cities Fairs Cup takes three years to finish. After a 2–2 draw in London, Barça win the second leg of the final 6–0 against a London selection.',
    `${WIKI}, 1958 Inter-Cities Fairs Cup final`,
  ),
  trophy(
    '1979-05-16',
    'Basel: the first Cup Winners’ Cup',
    'Around 30,000 fans travel to Switzerland and see Barça beat Fortuna Düsseldorf 4–3 after extra time. Migueli plays the final with a broken collarbone.',
    `${CLUB}, 1978–88. More members, more stars`,
  ),
  trophy(
    '1985-03-24',
    'League champions after eleven years',
    'In Valladolid, goalkeeper Urruti saves a penalty in the 88th minute and the 2–1 win gives Barça the league with four games left. “Urruti, I love you”, shouts the radio commentator Joaquim Maria Puyal.',
    `${CLUB}, 1978–88. More members, more stars`,
  ),
  trophy(
    '1992-05-20',
    'Wembley: the first European Cup',
    '“Go out and enjoy it”, Johan Cruyff tells his players. In the 111th minute Ronald Koeman’s free kick beats Sampdoria 1–0, and the Dream Team wins the cup that had escaped Barça in the finals of 1961 and 1986.',
    `${CLUB}, 1988–96. The era of the Dream Team and 1978–88. More members, more stars`,
  ),
  trophy(
    '1997-05-14',
    'The fourth Cup Winners’ Cup',
    'A penalty by Ronaldo beats Paris Saint-Germain 1–0 in Rotterdam. It is Barça’s fourth title in this competition, more than any other club.',
    `${WIKI}, 1997 UEFA Cup Winners’ Cup final and List of FC Barcelona records and statistics`,
  ),
  trophy(
    '2006-05-17',
    'Paris: the second Champions League',
    'Goals by Eto’o and Belletti beat Arsenal 2–1 at the Stade de France. Fourteen years after Wembley, Frank Rijkaard’s team, led by Ronaldinho, are champions of Europe.',
    `${CLUB}, 1996–2008. Barça reaches its century`,
  ),
  trophy(
    '2009-05-27',
    'Rome and the first treble',
    'Goals by Eto’o and Messi beat Manchester United 2–0. With the league and the Copa del Rey already won, Guardiola’s team are the first in Spain to take all three in one season.',
    `${CLUB}, 2008–20. The best years in our history`,
  ),
  trophy(
    '2009-12-19',
    'Six out of six',
    'The Club World Cup, won 2–1 against Estudiantes, is the sixth trophy of 2009 after the treble and the Spanish and European Super Cups. No team had won all six in one year before.',
    `${CLUB}, 2008–20. The best years in our history; ${WIKI}, List of FC Barcelona records and statistics`,
  ),
  trophy(
    '2011-05-28',
    'Wembley again: the fourth Champions League',
    'Pedro, Messi and Villa score in a 3–1 win over Manchester United that many call one of the best performances seen in a final. Puyol lets Éric Abidal lift the trophy.',
    `${CLUB}, 2008–20. The best years in our history`,
  ),
  trophy(
    '2015-06-06',
    'Berlin and the second treble',
    'Luis Enrique’s team, with Messi, Luis Suárez and Neymar in attack, beat Juventus 3–1. Barça become the first European club to win the treble twice.',
    `${CLUB}, 2008–20. The best years in our history; ${WIKI}, History of FC Barcelona`,
  ),
  trophy(
    '2021-05-16',
    'The women’s team conquer Europe',
    'A 4–0 win over Chelsea in Gothenburg gives the women’s team their first Champions League, part of a treble with the league and the cup.',
    `${WIKI}, FC Barcelona Femení and 2021 UEFA Women’s Champions League final`,
  ),
  trophy(
    '2025-05-15',
    'Flick’s domestic treble',
    'A 2–0 win at Espanyol, opened by Lamine Yamal, seals the 28th league title. With the Spanish Super Cup and the 32nd Copa del Rey, Barça win every Spanish trophy in Hansi Flick’s first season.',
    `${CLUB}, match report and 2021–… A new horizon`,
  ),
  trophy(
    '2026-05-10',
    'The 29th league title, won in a Clásico',
    'Marcus Rashford and Ferran Torres score in a 2–0 win over Real Madrid that decides the league with three games left. It is the first time Barça have clinched the title in a Clásico.',
    `${CLUB}, The 29th league title in FC Barcelona history`,
  ),

  // ----- legends -----
  legend(
    'Joan Gamper',
    '1899–1903',
    'Founder, first captain and a forward who scored more than two goals a game. He was president five times between 1908 and 1925, the first time to save a club that was down to 38 members.',
  ),
  legend(
    'Paulino Alcántara',
    '1912–1927',
    'Born in the Philippines, he was still 15 when he first played for Barça. He scored about a goal a game, and his club record stood until Messi. His shot was said to tear nets. He retired to become a doctor.',
  ),
  legend(
    'Josep Samitier',
    '1918–1933',
    'The first great idol of Catalan football, called the “lobster man” for his acrobatic leaps. He later coached the team to the 1944–45 league title and brought Kubala to the club.',
  ),
  legend(
    'César Rodríguez',
    '1939–1955',
    'A centre forward famous for diving headers from corners. His 232 goals in official matches were the club record for some sixty years, until Messi passed him. He won five leagues.',
  ),
  legend(
    'Antoni Ramallets',
    '1947–1961',
    'The goalkeeper of the Five Cups team and winner of six leagues. He took the Zamora Trophy for the best goalkeeper five times. The 1950 World Cup in Brazil made him the “Cat of Maracanã”.',
  ),
  legend(
    'Joan Segarra',
    '1949–1964',
    'The “Great Captain”: a versatile defender known for his fair play, who led the team through the fifties. He won four leagues and six Spanish Cups.',
  ),
  legend(
    'Ladislao Kubala',
    '1950–1961',
    'The Hungarian arrived with a team of refugees from Eastern Europe and changed the club. He curled free kicks nobody had seen before, scored seven goals in one league match, and drew the crowds that made Camp Nou necessary.',
  ),
  legend(
    'Carles Rexach',
    '1965–1981',
    'A winger from Barcelona with a fine touch and a feared free kick. He played beside Cruyff, then sat beside him on the bench as assistant coach of the Dream Team.',
  ),
  legend(
    'Johan Cruyff',
    '1973–1978, coach 1988–1996',
    'He won the Ballon d’Or three times as a player. As a coach he gave Barça four leagues in a row, the first European Cup and the passing game that the club still calls its own.',
  ),
  legend(
    'Migueli',
    '1973–1989',
    'A fearless centre back nicknamed “Tarzan”. He held the club’s appearance record from 1986 until Xavi passed him, and won three Cup Winners’ Cups.',
  ),
  legend(
    'Quini',
    '1980–1984',
    'The league’s top scorer in both of his first two seasons. In March 1981 he was kidnapped and held for 25 days. Freed unharmed, he scored twice in that year’s cup final against his old club, Sporting Gijón.',
  ),
  legend(
    'Ronald Koeman',
    '1989–1995',
    'The scorer of the goal at Wembley in 1992. His long passes started the Dream Team’s attacks, and with 106 goals he is the defender who has scored most for the club.',
  ),
  legend(
    'Hristo Stoichkov',
    '1990–1995, 1996–1998',
    'The Bulgarian forward brought goals and fighting spirit to the Dream Team. He won the European Cup, five leagues and the Ballon d’Or with Barça.',
  ),
  legend(
    'Josep Guardiola',
    '1990–2001, coach 2008–2012',
    'The number 4 who directed Cruyff’s Dream Team from midfield. He came back as coach, trusted the players of La Masia and won 14 trophies in four seasons, six of them in 2009.',
  ),
  legend(
    'Rivaldo',
    '1997–2002',
    'A left foot that scored from everywhere: 136 goals in 253 matches. He won two leagues and the 1999 Ballon d’Or.',
  ),
  legend(
    'Xavi Hernández',
    '1998–2015',
    'The midfielder who set the rhythm of Barça’s best years: eight leagues and four Champions Leagues in 767 official matches. As coach he returned to win the 2022–23 league.',
    `${CLUB}, Legendary Players and 2008–20. The best years in our history`,
  ),
  legend(
    'Carles Puyol',
    '1999–2014',
    'Captain from 2004 until he retired. A one-club man who played 593 official matches and won six leagues and three Champions Leagues by defending every ball as if it were the last.',
    `${CLUB}, Legendary Players; ${WIKI}, Carles Puyol`,
  ),
  legend(
    'Andrés Iniesta',
    '2002–2018',
    'He came to La Masia at 12 and left with nine leagues and four Champions Leagues. Quiet and light on his feet, he found space where there was none. In 2015 the Bernabéu applauded him as it had Ronaldinho.',
    `${CLUB}, Legendary Players; ${WIKI}, Andrés Iniesta`,
  ),
  legend(
    'Víctor Valdés',
    '2002–2014',
    'First-choice goalkeeper for twelve seasons and 535 matches. His saves in the 2006 final in Paris kept Barça in the game. He won the Zamora Trophy five times.',
    `${CLUB}, 2008–20. The best years in our history; ${WIKI}, Víctor Valdés`,
  ),
  legend(
    'Ronaldinho',
    '2003–2008',
    'He arrived at a club in trouble and made it smile again. Two leagues, the 2006 Champions League and a Ballon d’Or followed, and in 2005 even the Bernabéu stood up to applaud him.',
  ),
  legend(
    'Leo Messi',
    '2004–2021',
    'For the club, the greatest player ever to wear its shirt. He came from Argentina at 13. He holds the club records for matches (778) and goals (672), and won ten leagues and four Champions Leagues.',
  ),
  legend(
    'Samuel Eto’o',
    '2004–2009',
    'The “indomitable lion” scored in both Champions League finals he played for Barça, in 2006 and 2009, and 108 goals in 144 league matches.',
  ),
  legend(
    'Sergio Busquets',
    '2008–2023',
    'From the third division to the sextuple in a single season. The holding midfielder behind Xavi and Iniesta played 722 matches, won nine leagues and ended as captain.',
  ),
];

export interface ClubHistoryLoadResult {
  added: number;
  /** Already in the database: same category and title. */
  skipped: number;
}

/**
 * Adds the entries that are not there yet, published and recorded as created by `adminId`.
 * Nothing is changed or deleted, so an entry an administrator has edited or hidden stays as it is.
 * dryRun: count only, write nothing.
 */
export async function loadClubHistory(
  prisma: PrismaClient,
  adminId: string,
  dryRun = false,
): Promise<ClubHistoryLoadResult> {
  const key = (e: { category: HistoryCategory; title: string }) =>
    `${e.category}|${e.title}`;
  const existing = await prisma.historyEntry.findMany({
    select: { category: true, title: true },
  });
  const known = new Set(existing.map(key));
  const missing = CLUB_HISTORY.filter((e) => !known.has(key(e)));

  if (!dryRun && missing.length > 0) {
    // One statement: either every missing entry is added or none is.
    await prisma.historyEntry.createMany({
      data: missing.map((e) => ({
        ...e,
        eventDate: e.eventDate === null ? null : new Date(e.eventDate),
        status: PublishStatus.PUBLISHED,
        createdById: adminId,
      })),
    });
  }
  return {
    added: missing.length,
    skipped: CLUB_HISTORY.length - missing.length,
  };
}
