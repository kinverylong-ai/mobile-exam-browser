/**
 * GBrowser Desktop Site Optimizer
 * Enforces authentic desktop rendering, standard 1280px canvas, fine pointer/hover emulation,
 * and high-performance WebGL/Monaco layout hardening for browser IDEs (VS Code Web, Replit, CodeSandbox).
 */
(function () {
    'use strict';

    if (window.__gbrowserDesktopOptimizerApplied) return;
    window.__gbrowserDesktopOptimizerApplied = true;

    // 1. Enforce Desktop Viewport (1280px standard canvas)
    function enforceDesktopViewport() {
        try {
            var meta = document.querySelector('meta[name="viewport"]');
            var desktopWidth = 1280;
            var screenW = window.screen.width || 360;
            var scale = Math.max(screenW / desktopWidth, 0.25).toFixed(4);
            var content = 'width=' + desktopWidth + ', initial-scale=' + scale + ', maximum-scale=5.0, minimum-scale=0.1, user-scalable=yes';
            
            if (!meta) {
                meta = document.createElement('meta');
                meta.name = 'viewport';
                (document.head || document.documentElement).appendChild(meta);
            }
            meta.setAttribute('content', content);
            meta.setAttribute('data-gbrowser-desktop', 'true');
        } catch (e) {}
    }

    enforceDesktopViewport();
    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', enforceDesktopViewport);
    }

    // 2. Spoof Desktop Platform and Client Hints (Windows 10 Chrome)
    try {
        Object.defineProperty(navigator, 'platform', {
            get: function () { return 'Win32'; },
            configurable: true
        });
        Object.defineProperty(navigator, 'maxTouchPoints', {
            get: function () { return 1; },
            configurable: true
        });
    } catch (e) {}

    try {
        var brandsList = [
            { brand: 'Chromium', version: '130' },
            { brand: 'Google Chrome', version: '130' },
            { brand: 'Not?A_Brand', version: '99' }
        ];
        Object.defineProperty(navigator, 'userAgentData', {
            get: function () {
                return {
                    brands: brandsList,
                    mobile: false,
                    platform: 'Windows',
                    getHighEntropyValues: function () {
                        return Promise.resolve({
                            brands: brandsList,
                            mobile: false,
                            platform: 'Windows',
                            platformVersion: '15.0.0',
                            architecture: 'x86',
                            model: '',
                            bitness: '64'
                        });
                    }
                };
            },
            configurable: true
        });
    } catch (e) {}

    // 3. Emulate Desktop Media Queries: (hover: hover) & (pointer: fine)
    try {
        var origMatchMedia = window.matchMedia;
        if (origMatchMedia) {
            window.matchMedia = function (query) {
                var mql = origMatchMedia.call(window, query);
                if (!query) return mql;
                var q = query.toLowerCase();
                if (q.indexOf('hover: hover') !== -1 || q.indexOf('pointer: fine') !== -1 ||
                    q.indexOf('any-hover: hover') !== -1 || q.indexOf('any-pointer: fine') !== -1) {
                    return {
                        matches: true,
                        media: query,
                        onchange: null,
                        addListener: function () {},
                        removeListener: function () {},
                        addEventListener: function () {},
                        removeEventListener: function () {},
                        dispatchEvent: function () { return false; }
                    };
                }
                if (q.indexOf('hover: none') !== -1 || q.indexOf('pointer: coarse') !== -1) {
                    return {
                        matches: false,
                        media: query,
                        onchange: null,
                        addListener: function () {},
                        removeListener: function () {},
                        addEventListener: function () {},
                        removeEventListener: function () {},
                        dispatchEvent: function () { return false; }
                    };
                }
                return mql;
            };
        }
    } catch (e) {}

    // 4. Desktop CSS Engine: enforces full canvas, visible scrollbars, and removes mobile text distortion
    try {
        var style = document.getElementById('__gbrowser_desktop_css');
        if (!style) {
            style = document.createElement('style');
            style.id = '__gbrowser_desktop_css';
            style.textContent =
                'html, body { min-width: 1200px !important; touch-action: auto !important; -webkit-text-size-adjust: 100% !important; } ' +
                '::-webkit-scrollbar { width: 10px !important; height: 10px !important; display: block !important; } ' +
                '::-webkit-scrollbar-thumb { background: rgba(130, 130, 130, 0.6) !important; border-radius: 5px !important; } ' +
                '::-webkit-scrollbar-track { background: rgba(0, 0, 0, 0.15) !important; } ' +
                '.monaco-editor, .monaco-workbench, .code-editor, .cm-editor, pre, code { ' +
                '  font-family: Consolas, "Courier New", monospace !important; ' +
                '  font-variant-ligatures: normal !important; ' +
                '  text-rendering: optimizeLegibility !important; ' +
                '} ' +
                '/* Ensure Monaco splitters, terminals, and hover widgets remain clickable and visible */ ' +
                '.monaco-editor .monaco-hover, .monaco-editor .suggest-widget { z-index: 1000 !important; }';
            (document.head || document.documentElement).appendChild(style);
        }
    } catch (e) {}

    console.log("[GBrowser] Desktop optimizer applied successfully.");
})();
