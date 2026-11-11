import { useHostTheme, Stack, Row, Text, H1, H2, Divider, Callout, type CSSProperties } from "cursor/canvas";

// Pocket6502's own colours (apps/pocket6502/.../Pocket6502Look.kt), so the cards look as on the phone.
const APP = {
  background: "#030704",
  panelRaised: "#0B160D",
  strip: "#050A06",
  phosphor: "#4DFF5B",
  bright: "#E3FFE5",
  muted: "#4E8A56",
  amber: "#FFC857",
  divider: "#12391A",
  group: "#C78BFF",
};
const mono: CSSProperties = { fontFamily: "'Courier New', monospace" };
const CARD_W = 128;
type Children = Parameters<typeof Stack>[0]["children"];

type Machine = "II" | "IIgs" | "C64";
interface Game {
  title: string;
  cover: string;
  machine: Machine;
  drive?: string;
  count?: string;
  info: string;
}

const GAMES: Game[] = [
  { title: "Ultima V", cover: "#2B4A8C", machine: "II", drive: "D1", count: "3 DISKS", info: "Role playing" },
  { title: "Arkanoid", cover: "#7A2B5C", machine: "IIgs", count: "2 DISKS", info: "Arcade" },
  { title: "Impossible Mission", cover: "#5C4A1E", machine: "C64", drive: "8", count: "2 DISKS", info: "Action" },
  { title: "Paradroid", cover: "#1E5C55", machine: "C64", count: "TAPE", info: "" },
];

const MACHINE_NAME: Record<Machine, string> = { II: "APPLE II", IIgs: "IIgs", C64: "C64" };

function Badge({ text, color }: { text: string; color: string }) {
  return (
    <span style={{ ...mono, fontSize: 9, fontWeight: 700, color, border: `1px solid ${color}99`, borderRadius: 4, padding: "0 4px", whiteSpace: "nowrap" }}>
      {text}
    </span>
  );
}

type Variant = "now" | "strip" | "info" | "corner" | "plain";

function Card({ game, variant }: { game: Game; variant: Variant }) {
  const inDrive = game.drive != null;
  const machineInStrip = (variant === "now" && game.machine === "IIgs") || variant === "strip";
  // The strip's longest set that fits, as CardBadges.longestThatFits does.
  const driveLabel = game.drive ? (machineInStrip && variant === "strip" ? game.drive : `IN ${game.drive}`) : null;
  const count = game.count && machineInStrip && variant === "strip" && game.drive ? game.count.replace(" DISKS", "") : game.count;
  const info = variant === "info" ? [MACHINE_NAME[game.machine], game.info].filter(Boolean).join(" · ") : game.info;
  return (
    <div style={{ width: CARD_W, background: APP.panelRaised, border: `1px solid ${inDrive ? APP.phosphor : APP.divider}`, borderRadius: 8, overflow: "hidden", flexShrink: 0 }}>
      <div style={{ position: "relative", width: "100%", aspectRatio: "1.46", background: game.cover, display: "flex", alignItems: "center", justifyContent: "center", padding: 6, boxSizing: "border-box" }}>
        <span style={{ ...mono, color: "#F0F0F0", fontSize: 12, textAlign: "center", lineHeight: "14px" }}>{game.title.toUpperCase()}</span>
        {variant === "now" && game.machine === "IIgs" && (
          <div style={{ position: "absolute", top: 0, left: 0, right: 0, height: 3, background: APP.group }} />
        )}
        {variant === "corner" && (
          <span style={{ ...mono, position: "absolute", top: 0, left: 0, fontSize: 8, fontWeight: 700, color: APP.background, background: APP.group, padding: "1px 4px", borderBottomRightRadius: 4 }}>
            {MACHINE_NAME[game.machine]}
          </span>
        )}
      </div>
      <div style={{ height: 20, background: APP.strip, display: "flex", alignItems: "center", padding: "0 5px", gap: 4 }}>
        <div style={{ display: "flex", gap: 4, flex: 1, minWidth: 0 }}>
          {driveLabel && <Badge text={driveLabel} color={APP.amber} />}
          {machineInStrip && <Badge text={variant === "now" ? "IIgs" : game.machine} color={APP.group} />}
        </div>
        {count && <Badge text={count} color={APP.phosphor} />}
      </div>
      <div style={{ padding: "6px 7px" }}>
        <div style={{ ...mono, color: APP.phosphor, fontSize: 12, lineHeight: "14px", height: 28, overflow: "hidden" }}>{game.title}</div>
        <div style={{ ...mono, color: APP.muted, fontSize: 9, lineHeight: "11px", height: 11, marginTop: 2, whiteSpace: "nowrap", overflow: "hidden", textOverflow: "ellipsis" }}>{info}</div>
      </div>
    </div>
  );
}

function Phone({ children }: { children: Children }) {
  return <div style={{ background: APP.background, borderRadius: 10, padding: 12, display: "inline-block" }}>{children}</div>;
}

function Cards({ variant, games = GAMES }: { variant: Variant; games?: Game[] }) {
  return (
    <div style={{ display: "flex", gap: 8 }}>
      {games.map((g) => <Card key={g.title} game={g} variant={variant} />)}
    </div>
  );
}

function SectionHeader({ text, count }: { text: string; count: number }) {
  return (
    <div style={{ ...mono, color: APP.muted, fontSize: 10, letterSpacing: 1, padding: "2px 0 6px", borderBottom: `1px solid ${APP.divider}`, marginBottom: 8 }}>
      {text} <span style={{ color: APP.divider }}>·</span> {count}
    </div>
  );
}

function Chip({ text, on }: { text: string; on?: boolean }) {
  return (
    <span style={{ ...mono, fontSize: 10, color: on ? APP.background : APP.phosphor, background: on ? APP.phosphor : "transparent", border: `1px solid ${APP.phosphor}88`, borderRadius: 4, padding: "2px 8px" }}>
      {text}
    </span>
  );
}

function Option({ letter, title, verdict, children, good, bad }: { letter: string; title: string; verdict?: string; children: Children; good: string[]; bad: string[] }) {
  const theme = useHostTheme();
  return (
    <Stack gap={10}>
      <Row gap={8} align="center">
        <H2>{letter}. {title}</H2>
        {verdict && <Text tone="secondary" size="small">{verdict}</Text>}
      </Row>
      <Row gap={20} align="start" wrap>
        <Phone>{children}</Phone>
        <Stack gap={6} style={{ maxWidth: 360 }}>
          {good.map((g) => <Text key={g} size="small"><span style={{ color: theme.text.secondary }}>+ </span>{g}</Text>)}
          {bad.map((b) => <Text key={b} size="small" tone="secondary">– {b}</Text>)}
        </Stack>
      </Row>
    </Stack>
  );
}

export default function LibraryCardMachineTags() {
  return (
    <Stack gap={22} style={{ padding: 20 }}>
      <Stack gap={6}>
        <H1>Library cards: showing the machine</H1>
        <Text tone="secondary">
          The same four games in each design: an Apple II game in D1, a IIgs game, a C64 disk game in drive 8, and a C64 tape game.
          Each mark shows the machine BOOT starts the game on. It's never inferred from the folder, and it never claims compatibility.
        </Text>
      </Stack>

      <Option letter="Now" title="Only the IIgs is marked" good={["Nothing new to learn"]} bad={["In a mixed folder the Apple II card and the C64 cards look the same", "The IIgs is marked twice: the purple edge and the strip badge"]}>
        <Cards variant="now" />
      </Option>
      <Divider />

      <Option letter="A" title="Every card says its machine on the strip" good={["Says the machine on every card"]} bad={["The strip is already full: a card in a drive drops to D1 and a bare count (see Ultima V, Impossible Mission)", "On a phone with four columns it gets worse", "Every card in a C64-only folder says C64: noise"]}>
        <Cards variant="strip" />
      </Option>
      <Divider />

      <Option letter="B" title="The machine leads the info line" verdict="no new space used" good={["The strip keeps the drive and the full count", "Uses a line that's often empty", "Works for any machine family, now and later"]} bad={["Muted text: easy to miss when scanning the grid", "Pushes the genre or subtitle to the right, so long ones get cut"]}>
        <Cards variant="info" />
      </Option>
      <Divider />

      <Option letter="C" title="A tab in the picture's corner" good={["Seen at a glance, and the strip is untouched"]} bad={["Covers a corner of the picture (the cards avoid covering the picture today, because game titles sit at the top)", "Every C64 card in a C64-only folder carries a tab"]}>
        <Cards variant="corner" />
      </Option>
      <Divider />

      <Option letter="D" title="Sections, only when a folder mixes machines" verdict="a fact, not a guess" good={["Cards carry no machine mark at all: the strip loses the IIgs badge and gets room back", "Headers appear only when the folder really holds more than one machine, which the app knows from the files", "A one-machine folder looks exactly as it does today, minus the IIgs badge"]} bad={["Changes the grid's order from A–Z to machine, then A–Z", "The A–Z letter strip needs to jump within sections"]}>
        <Stack gap={4}>
          <SectionHeader text="APPLE II" count={1} />
          <Cards variant="plain" games={[GAMES[0]]} />
          <div style={{ height: 8 }} />
          <SectionHeader text="APPLE IIgs" count={1} />
          <Cards variant="plain" games={[GAMES[1]]} />
          <div style={{ height: 8 }} />
          <SectionHeader text="COMMODORE 64" count={2} />
          <Cards variant="plain" games={[GAMES[2], GAMES[3]]} />
        </Stack>
      </Option>
      <Divider />

      <Option letter="E" title="Filter buttons, only when a folder mixes machines" good={["Cards carry no machine mark: the grid stays A–Z", "Narrowing to one machine is handy in a big mixed folder", "Shown only when the folder holds more than one machine"]} bad={["Until you filter, you can't tell an Apple II card from a C64 one", "One more row above the grid"]}>
        <Stack gap={10}>
          <div style={{ display: "flex", gap: 6 }}>
            <Chip text="ALL" on />
            <Chip text="APPLE II" />
            <Chip text="IIgs" />
            <Chip text="C64" />
          </div>
          <Cards variant="plain" />
        </Stack>
      </Option>

      <Callout tone="info" title="Combinations work too">
        B or C can sit alongside E. D already groups by machine, so it needs no per-card mark.
      </Callout>
    </Stack>
  );
}
