import type { RoleKey, FactionKey } from '../types';

// 角色枚举 -> 中文显示名（与后端 Role.displayName 对齐）
export const ROLE_NAME: Record<RoleKey, string> = {
  MERLIN: '梅林',
  PERCIVAL: '派西维尔',
  SERVANT: '平民',
  MORGANA: '莫甘娜',
  ASSASSIN: '刺客',
  MORDRED: '莫德雷德',
  OBERON: '奥伯伦',
};

export const FACTION_NAME: Record<FactionKey, string> = {
  GOOD: '忠臣',
  EVIL: '爪牙',
};

// 角色 -> 卡牌图片文件名（不带路径前缀）
// 平民与爪牙在展示时随机抽取一张，见 pickRoleImage
const ROLE_IMAGE: Record<RoleKey, string> = {
  MERLIN: '梅林.png',
  PERCIVAL: '派西维尔.png',
  SERVANT: '平民1.png',
  MORGANA: '莫甘娜.png',
  ASSASSIN: '刺客.png',
  MORDRED: '莫德雷德.png',
  OBERON: '奥伯伦.png',
};

// 角色技能描述（与后端规则一致）
export const ROLE_SKILL: Record<RoleKey, string> = {
  MERLIN: '能识别爪牙身份，但看不到莫德雷德。必须全程隐藏身份，否则爪牙可刺杀你。',
  PERCIVAL: '知道谁是梅林、谁是莫甘娜，但无法区分二者。是梅林的掩护，负责帮梅林挡刀。',
  SERVANT: '无特殊能力，靠推理和发言帮助忠臣获胜。',
  MORGANA: '伪装成梅林，让派西维尔分不清真假梅林。',
  ASSASSIN: '游戏结束时负责刺杀梅林，猜中则爪牙获胜。',
  MORDRED: '对梅林隐形，梅林无法识别你的身份。',
  OBERON: '不认识其他爪牙，其他爪牙也不认识你，单独行动。',
};

const SERVANT_POOL = ['平民1.png', '平民2.png', '平民3.png', '平民4.png', '平民5.png'];
const MINION_POOL = ['爪牙1.png', '爪牙2.png'];

// 根据角色（可含阵营）返回图片路径；平民/爪牙随机抽取一张
export function pickRoleImage(role: RoleKey): string {
  if (role === 'SERVANT') {
    const img = SERVANT_POOL[Math.floor(Math.random() * SERVANT_POOL.length)];
    return `/roles/${img}`;
  }
  return `/roles/${ROLE_IMAGE[role]}`;
}

// 爪牙图片（供后续扩展或通用爪牙占位使用）
export function pickMinionImage(): string {
  const img = MINION_POOL[Math.floor(Math.random() * MINION_POOL.length)];
  return `/roles/${img}`;
}

export function isGood(faction: FactionKey): boolean {
  return faction === 'GOOD';
}

export function roleFaction(role: RoleKey): FactionKey {
  return role === 'MERLIN' || role === 'PERCIVAL' || role === 'SERVANT'
    ? 'GOOD'
    : 'EVIL';
}

export function roleDisplayName(role: string | null): string {
  if (!role) return '';
  return ROLE_NAME[role as RoleKey] ?? role;
}

export function factionDisplayName(faction: string | null): string {
  if (!faction) return '';
  return FACTION_NAME[faction as FactionKey] ?? faction;
}

// 固定角色图片（图鉴/身份卡等需要稳定映射的场景，平民用固定图）
export function getRoleImage(role: RoleKey): string {
  return `/roles/${ROLE_IMAGE[role]}`;
}
