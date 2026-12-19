import assert from 'node:assert/strict';
import { describe, it } from 'node:test';
import { resolveEndpointUrl, validateAiConfig } from '../src/aiClient.js';
import { exportVocabJson, parseVocabJson } from '../src/vocabJson.js';

describe('Server AI Client & VocabJson Helpers', () => {
  it('resolves provider endpoints across OpenAI, Anthropic, and Gemini', () => {
    assert.equal(
      resolveEndpointUrl({
        providerId: 'openai',
        apiKey: 'k',
        baseUrl: 'https://api.openai.com/v1/',
        model: 'gpt-4o-mini',
        apiFormat: 'openai',
      }),
      'https://api.openai.com/v1/chat/completions',
    );
    assert.equal(
      resolveEndpointUrl({
        providerId: 'anthropic',
        apiKey: 'k',
        baseUrl: 'https://api.anthropic.com/v1',
        model: 'claude-haiku-4-5',
        apiFormat: 'anthropic',
      }),
      'https://api.anthropic.com/v1/messages',
    );
    assert.equal(
      resolveEndpointUrl({
        providerId: 'gemini',
        apiKey: 'k',
        baseUrl: 'https://generativelanguage.googleapis.com/v1beta',
        model: 'gemini-2.5-flash',
        apiFormat: 'gemini',
      }),
      'https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent',
    );
  });

  it('rejects incomplete AI configs cleanly', () => {
    assert.throws(() =>
      validateAiConfig({
        providerId: 'openai',
        apiKey: '',
        baseUrl: 'https://api.openai.com/v1',
        model: 'gpt-4o-mini',
        apiFormat: 'openai',
      }),
    );
  });

  it('round-trips VocabJson export and flexible fenced/alias import', () => {
    const exported = exportVocabJson({
      title: 'Travel',
      description: 'Core words',
      languageAName: 'German',
      languageBName: 'Spanish',
      cards: [{ languageA: 'der Bahnhof', languageB: 'la estación', notes: 'f.' }],
    });
    const imported = parseVocabJson(`Here is your JSON:\n\`\`\`json\n${exported}\n\`\`\``);
    assert.equal(imported.length, 1);
    assert.equal(imported[0].title, 'Travel');
    assert.equal(imported[0].cards[0].languageB, 'la estación');
  });
});
