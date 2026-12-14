#!/usr/bin/env node
'use strict';

const fs = require('fs');
const path = require('path');
const http = require('http');
const os = require('os');

const SERVER = { name: 'cinebar-bridge', version: '1.1.0' };


function candidateConfigs()
{
    const list = [];

    if (process.env.BBS_BRIDGE_CONFIG) list.push(process.env.BBS_BRIDGE_CONFIG);
    if (process.argv[2]) list.push(path.join(process.argv[2], 'config', 'bbs', 'cinebar_bridge.json'));

    list.push(path.join(__dirname, '..', 'versions', '1.20.4', 'run', 'config', 'bbs', 'cinebar_bridge.json'));
    list.push(path.join(__dirname, '..', 'versions', '1.21.1', 'run', 'config', 'bbs', 'cinebar_bridge.json'));
    list.push(path.join(__dirname, '..', 'versions', '1.20.1', 'run', 'config', 'bbs', 'cinebar_bridge.json'));
    list.push(path.join(process.env.APPDATA || path.join(os.homedir(), 'AppData', 'Roaming'), '.minecraft', 'config', 'bbs', 'cinebar_bridge.json'));

    return list;
}

function readConfig()
{
    for (const file of candidateConfigs())
    {
        try
        {
            if (fs.existsSync(file))
            {
                const data = JSON.parse(fs.readFileSync(file, 'utf8'));

                if (data.token) return { port: data.port || 25599, token: data.token, file };
            }
        }
        catch (e) {}
    }

    return null;
}

function call(route, body, timeout)
{
    return new Promise((resolve, reject) =>
    {
        const config = readConfig();

        if (!config)
        {
            reject(new Error('Bridge config not found. Turn the bridge on from the CineBar header (it writes config/bbs/cinebar_bridge.json). Looked in: ' + candidateConfigs().join(' | ')));
            return;
        }

        const payload = Buffer.from(JSON.stringify(body || {}), 'utf8');
        const request = http.request({
            host: '127.0.0.1',
            port: config.port,
            path: route,
            method: 'POST',
            timeout: timeout || 60000,
            headers: {
                'Content-Type': 'application/json',
                'Content-Length': payload.length,
                'Authorization': 'Bearer ' + config.token
            }
        }, (response) =>
        {
            const chunks = [];

            response.on('data', (chunk) => chunks.push(chunk));
            response.on('end', () =>
            {
                try
                {
                    const data = JSON.parse(Buffer.concat(chunks).toString('utf8'));

                    if (data.error) reject(new Error(data.error));
                    else resolve(data);
                }
                catch (e)
                {
                    reject(e);
                }
            });
        });

        request.on('timeout', () => request.destroy(new Error('Bridge timed out')));
        request.on('error', (e) => reject(new Error('Minecraft is not running or the bridge is off (' + e.message + ').')));
        request.write(payload);
        request.end();
    });
}

const INSTRUCTIONS = [
    'Live bridge into Minecraft 1.20.4 + BBS mod (film/animation editor). The game must be running with a film open in the BBS film editor.',
    'Workflow: bbs_status (what is open, characters, bones) -> bbs_inspect (read the real keyframes/forms/camera) -> bbs_guide (CineBar language) -> bbs_validate_script -> bbs_apply_script -> bbs_film seek/play -> bbs_screenshot to check visually.',
    'CineBar scripts: start with #units=deg and #mode=absolute; every command inside "@tick N easing" blocks; pose-only scripts are valid.',
    'Blockbuster 1.12.2 morph codes: bbs_import_blockbuster (default mode animation = motion only, model unchanged).',
    'World actions (blocks, sounds, weather) only run while the film plays. Use bbs_log for errors.'
].join('\n');


const TOOLS = [
    {
        name: 'bbs_status',
        description: 'Shows what the running Minecraft/BBS game is doing: world, open screen, time of day, open film, cursor tick, playback, the film\'s characters (replays) and, for the selected one, its bones and body parts. Call this first.',
        inputSchema: { type: 'object', properties: {} },
        run: async () => text(JSON.stringify(await call('/status'), null, 2))
    },
    {
        name: 'bbs_guide',
        description: 'Returns the full CineBar language reference (all commands, particle presets, vanilla particles, sounds, world/camera commands) with live data for the selected character. Read it before writing scripts.',
        inputSchema: { type: 'object', properties: {} },
        run: async () => text((await call('/guide')).text)
    },
    {
        name: 'bbs_validate_script',
        description: 'Checks an CineBar script in the open film editor without changing anything. Returns OK or the error line.',
        inputSchema: {
            type: 'object',
            properties: {
                script: { type: 'string', description: 'The full CineBar script' },
                replay: { type: 'string', description: 'Optional character (replay) name or id to select first' }
            },
            required: ['script']
        },
        run: async (a) => text((await call('/script', { script: a.script, apply: false, replay: a.replay })).text)
    },
    {
        name: 'bbs_apply_script',
        description: 'Applies an CineBar script to the selected character in the open film editor (same as pressing Apply / Generate). Optional tick moves the playhead first (the script starts there).',
        inputSchema: {
            type: 'object',
            properties: {
                script: { type: 'string', description: 'The full CineBar script' },
                tick: { type: 'integer', description: 'Playhead tick where the script starts (default: current)' },
                replay: { type: 'string', description: 'Optional character (replay) name or id to select first' }
            },
            required: ['script']
        },
        run: async (a) => text((await call('/script', { script: a.script, apply: true, tick: a.tick, replay: a.replay })).text)
    },
    {
        name: 'bbs_film',
        description: 'Controls film playback in the editor: play, stop, toggle or seek. World actions (blocks, sounds, time, weather) only run while the film plays.',
        inputSchema: {
            type: 'object',
            properties: {
                action: { type: 'string', enum: ['play', 'stop', 'toggle', 'seek'] },
                tick: { type: 'integer', description: 'Move the playhead here first' }
            },
            required: ['action']
        },
        run: async (a) => text((await call('/film', { action: a.action, tick: a.tick })).text)
    },
    {
        name: 'bbs_clear_everything',
        description: 'DESTRUCTIVE: wipes the selected character\'s whole animation (pose/property keyframes, movement, items, all action clips, command-bar particles and command-bar cameras). First call it WITHOUT confirm to get the list of risks, show them to the user, and only call again with confirm=true after the user explicitly says yes.',
        inputSchema: {
            type: 'object',
            properties: { confirm: { type: 'boolean', description: 'true only after the user explicitly approved the listed risks' } }
        },
        run: async (a) => text((await call('/clear', { confirm: a.confirm === true })).text)
    },
    {
        name: 'bbs_import_blockbuster',
        description: 'Imports a Blockbuster / Metamorph / Chameleon (Minecraft 1.12.2) morph share code (SNBT like {Name:"sequencer",List:[...]} or {Name:"blockbuster.X",...}). Default mode "animation": only the MOTION (sequencer steps, poses, durations, easings) is keyframed onto the selected character from the playhead tick, on the pose_overlay/transform_overlay tracks; the character model is unchanged and no model files are needed. Mode "model": replaces the character form with the morph (needs the 1.12 model folders in BBS assets/models). Without confirm it only returns the preview; call again with confirm=true to apply.',
        inputSchema: {
            type: 'object',
            properties: {
                nbt: { type: 'string', description: 'The full morph code' },
                mode: { type: 'string', enum: ['animation', 'model'], description: 'animation (default) or model' },
                tick: { type: 'integer', description: 'Optional playhead tick to start the animation at (moves the playhead first)' },
                confirm: { type: 'boolean', description: 'true to apply, false/omitted = preview only' }
            },
            required: ['nbt']
        },
        run: async (a) =>
        {
            if (Number.isInteger(a.tick)) await call('/film', { action: 'seek', tick: a.tick });

            return text((await call('/import_blockbuster', { nbt: a.nbt, mode: a.mode || 'animation', confirm: a.confirm === true })).text);
        }
    },
    {
        name: 'bbs_inspect',
        description: 'Read-only: returns the raw data of the open BBS film so you can see EVERYTHING inside it. target: "replay" (selected or named character: keyframes of position/rotation/pose/items, properties tracks, action clips), "form" (the character form: model, texture, pose, body parts, animation states), "replays" (all characters), "camera" (all camera clips), "markers", "film" (whole film), "world" (blocks/terrain around the player). Large results are paged: pass offset = nextOffset to read on.',
        inputSchema: {
            type: 'object',
            properties: {
                target: { type: 'string', enum: ['replay', 'form', 'replays', 'camera', 'markers', 'film', 'world'] },
                replay: { type: 'string', description: 'Character (replay) name or id; default = selected' },
                offset: { type: 'integer', description: 'Character offset for paging (default 0)' },
                maxChars: { type: 'integer', description: 'Page size (default 60000, max 400000)' }
            }
        },
        run: async (a) =>
        {
            const data = await call('/inspect', { target: a.target || 'replay', replay: a.replay, offset: a.offset || 0, maxChars: a.maxChars || 60000 });

            return text('[' + data.target + '] chars ' + data.offset + '-' + (data.nextOffset < 0 ? data.totalChars : data.nextOffset) + ' of ' + data.totalChars
                + (data.nextOffset >= 0 ? ' (more: offset=' + data.nextOffset + ')' : '') + '\n' + data.text);
        }
    },
    {
        name: 'bbs_command',
        description: 'Runs a Minecraft command in singleplayer with full permissions and returns its output (e.g. "time set day", "weather clear", "tp @p 0 80 0", "gamemode creative").',
        inputSchema: {
            type: 'object',
            properties: { command: { type: 'string' } },
            required: ['command']
        },
        run: async (a) => text((await call('/command', { command: a.command })).text)
    },
    {
        name: 'bbs_demorph',
        description: 'Turns the player back to the normal skin (removes any BBS morph, e.g. a stuck Artificial Space Scene) and clears the space sky immediately.',
        inputSchema: { type: 'object', properties: {} },
        run: async () => text((await call('/demorph')).text)
    },
    {
        name: 'bbs_screenshot',
        description: 'Takes a screenshot of the game window and returns it as an image so the result can be checked visually.',
        inputSchema: {
            type: 'object',
            properties: { width: { type: 'integer', description: 'Image width (default 960)' } }
        },
        run: async (a) =>
        {
            const data = await call('/screenshot', { width: a.width || 960 });

            return { content: [{ type: 'image', data: data.image, mimeType: data.mimeType || 'image/jpeg' }, { type: 'text', text: 'Saved to ' + data.path }] };
        }
    },
    {
        name: 'bbs_log',
        description: 'Returns the last lines of the game log (logs/latest.log), useful to see errors or crashes.',
        inputSchema: {
            type: 'object',
            properties: { lines: { type: 'integer', description: 'How many lines (default 120)' } }
        },
        run: async (a) => text((await call('/log', { lines: a.lines || 120 })).text)
    }
];

function text(value)
{
    return { content: [{ type: 'text', text: String(value) }] };
}


function send(message)
{
    process.stdout.write(JSON.stringify(message) + '\n');
}

async function handle(message)
{
    const { id, method, params } = message;

    if (method === 'initialize')
    {
        return send({
            jsonrpc: '2.0', id,
            result: {
                protocolVersion: (params && params.protocolVersion) || '2024-11-05',
                capabilities: { tools: {} },
                serverInfo: SERVER,
                instructions: INSTRUCTIONS
            }
        });
    }

    if (method === 'tools/list')
    {
        return send({ jsonrpc: '2.0', id, result: { tools: TOOLS.map(({ name, description, inputSchema }) => ({ name, description, inputSchema })) } });
    }

    if (method === 'tools/call')
    {
        const tool = TOOLS.find((t) => t.name === (params && params.name));

        if (!tool)
        {
            return send({ jsonrpc: '2.0', id, error: { code: -32602, message: 'Unknown tool' } });
        }

        try
        {
            const result = await tool.run((params && params.arguments) || {});

            return send({ jsonrpc: '2.0', id, result });
        }
        catch (e)
        {
            return send({ jsonrpc: '2.0', id, result: { isError: true, content: [{ type: 'text', text: String(e.message || e) }] } });
        }
    }

    if (method === 'ping')
    {
        return send({ jsonrpc: '2.0', id, result: {} });
    }

    if (id !== undefined && id !== null && method && !method.startsWith('notifications/'))
    {
        return send({ jsonrpc: '2.0', id, error: { code: -32601, message: 'Method not found: ' + method } });
    }
}

let buffer = '';

process.stdin.setEncoding('utf8');
process.stdin.on('data', (chunk) =>
{
    buffer += chunk;

    let index;

    while ((index = buffer.indexOf('\n')) >= 0)
    {
        const line = buffer.slice(0, index).trim();

        buffer = buffer.slice(index + 1);

        if (!line) continue;

        try
        {
            handle(JSON.parse(line));
        }
        catch (e)
        {
            process.stderr.write('cinebar-bridge: bad message ' + e + '\n');
        }
    }
});
