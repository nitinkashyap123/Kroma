export type PromptStyle =
  | 'photographic'
  | 'cinematic'
  | 'anime'
  | '3d-render'
  | 'product'
  | 'minimal-poster';

export interface EnhancedPromptResult {
  enhanced: string;
  negative: string;
  score: number;
  addedTokens: string[];
}

const STYLE_MAP: Record<PromptStyle, string[]> = {
  photographic: [
    'shot on 35mm full-frame camera',
    'natural candid depth of field',
    'authentic skin and surface textures',
    'crisp optical clarity',
  ],
  cinematic: [
    'anamorphic widescreen composition',
    'dramatic volumetric key light',
    'subtle 35mm film grain',
    'teal and amber theatrical color grading',
  ],
  anime: [
    'high-craft cel-shaded illustration',
    'expressive clean linework',
    'luminous atmospheric sky',
    'dynamic studio keyframe framing',
  ],
  '3d-render': [
    'physically based subsurface materials',
    'global illumination ray-traced bounce light',
    'micro-beveled studio geometry',
    'ultra-clean octane aesthetic',
  ],
  product: [
    'editorial commercial studio lighting',
    'softbox rim highlights',
    'clean seamless matte backdrop',
    'razor-sharp macro focal plane',
  ],
  'minimal-poster': [
    'Swiss modernist visual hierarchy',
    'bold geometric negative space',
    'harmonious limited colour palette',
    'print-ready flat vector clarity',
  ],
};

const LIGHTING_MAP: Record<string, string> = {
  golden: 'warm golden-hour rim light with long soft shadows',
  neon: 'bicolor neon magenta and cyan reflections on wet surfaces',
  soft: 'diffused overcast daylight with gentle shadow falloff',
  dramatic: 'chiaroscuro high-contrast side lighting',
  studio: 'three-point balanced studio softbox setup',
};

const MOOD_MAP: Record<string, string> = {
  vivid: 'vibrant harmonious palette, energetic contrast',
  moody: 'muted atmospheric tones, poetic melancholy',
  warm: 'rich amber and terracotta warmth',
  cool: 'crisp arctic blues and clean neutral whites',
  retro: 'nostalgic faded kodak film color science',
};

export function enhancePromptLocally(
  basePrompt: string,
  options: {
    style: PromptStyle;
    lighting: keyof typeof LIGHTING_MAP;
    mood: keyof typeof MOOD_MAP;
    aspect: string;
    detailBoost: boolean;
  }
): EnhancedPromptResult {
  const clean = basePrompt.trim().replace(/\s+/g, ' ');
  const subject = clean || 'a minimalist desert studio lounge at twilight';
  const tokens: string[] = [];

  tokens.push(...STYLE_MAP[options.style]);
  if (LIGHTING_MAP[options.lighting]) tokens.push(LIGHTING_MAP[options.lighting]);
  if (MOOD_MAP[options.mood]) tokens.push(MOOD_MAP[options.mood]);
  if (options.detailBoost) {
    tokens.push('rule-of-thirds framing', 'rich foreground and background separation', 'sharp focus on focal subject');
  }
  if (options.aspect) tokens.push(`composed for ${options.aspect} frame`);

  const lower = subject.toLowerCase();
  const filtered = tokens.filter((t) => !lower.includes(t.split(' ')[0]));
  const enhanced = `${subject}, ${filtered.join(', ')}.`;

  const negative =
    'low resolution, blurry, watermark, text artifacts, overexposed highlights, muddy shadows, distorted proportions, duplicate limbs, harsh JPEG compression';

  const score = Math.min(
    99,
    40 +
      Math.min(20, Math.round(subject.split(' ').length * 2.5)) +
      filtered.length * 4 +
      (options.detailBoost ? 6 : 0)
  );

  return { enhanced, negative, score, addedTokens: filtered };
}
