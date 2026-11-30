package io.summerwarrior.loreweaver.ui.components

import android.annotation.SuppressLint
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddLink
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Label
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import io.summerwarrior.loreweaver.data.model.LoreLink
import io.summerwarrior.loreweaver.data.model.LoreNode
import io.summerwarrior.loreweaver.data.model.NodeCategory
import io.summerwarrior.loreweaver.ui.theme.ArcaneViolet
import io.summerwarrior.loreweaver.ui.theme.AstrolabeGold
import io.summerwarrior.loreweaver.ui.theme.ConcordatEmerald
import io.summerwarrior.loreweaver.ui.theme.DeepTwilightSurface
import io.summerwarrior.loreweaver.ui.theme.ElevatedCodexCard
import io.summerwarrior.loreweaver.ui.theme.GlassBorderSubtle
import io.summerwarrior.loreweaver.ui.theme.MeridianCyan
import io.summerwarrior.loreweaver.ui.theme.MutedStarlight
import io.summerwarrior.loreweaver.ui.theme.ObsidianNight
import io.summerwarrior.loreweaver.ui.theme.ParchmentWhite
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLDecoder

enum class D3GraphNodeFilter(val label: String) {
    ALL("All Lore"),
    CHARACTERS_AND_PLOT("Characters & Plot"),
    CHARACTERS_ONLY("Characters"),
    PLOT_ONLY("Plot & Events"),
    WORLD_AND_FACTIONS("World & Factions")
}

internal fun isNetworkAvailable(context: Context): Boolean {
    return try {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
        val activeNetwork = cm.activeNetwork ?: return false
        val capabilities = cm.getNetworkCapabilities(activeNetwork) ?: return false
        capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    } catch (_: Exception) {
        true
    }
}

private fun Color.toCssHex(): String {
    val argb = this.toArgb()
    return String.format("#%06X", 0xFFFFFF and argb)
}

private fun buildD3GraphPayloadJson(
    nodes: List<LoreNode>,
    links: List<LoreLink>,
    selectedNodeId: String?,
    linkingSourceNodeId: String?,
    highlightedNodeType: String?,
    showEdgeLabels: Boolean,
    categoryColorOverrides: Map<NodeCategory, String>
): String {
    val visibleIds = nodes.map { it.id }.toSet()
    val degreeCount = mutableMapOf<String, Int>()
    val validLinks = links.filter {
        it.sourceNodeId in visibleIds &&
            it.targetNodeId in visibleIds &&
            it.sourceNodeId != it.targetNodeId
    }
    validLinks.forEach { link ->
        degreeCount[link.sourceNodeId] = (degreeCount[link.sourceNodeId] ?: 0) + 1
        degreeCount[link.targetNodeId] = (degreeCount[link.targetNodeId] ?: 0) + 1
    }

    val nodesArray = JSONArray()
    nodes.forEach { node ->
        val accentHex = resolveNodeColor(node, categoryColorOverrides).toCssHex()
        val degree = degreeCount[node.id] ?: 0
        val initials = node.title
            .trim()
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercaseChar().toString() }
            .ifBlank { "?" }

        val shape = when (NodeCategory.fromString(node.nodeType)) {
            NodeCategory.CHARACTER -> "circle"
            NodeCategory.LOCATION -> "square"
            NodeCategory.TIMELINE_EVENT -> "diamond"
            NodeCategory.FACTION, NodeCategory.UNIVERSAL_LAW -> "hexagon"
            else -> "rounded"
        }

        nodesArray.put(
            JSONObject().apply {
                put("id", node.id)
                put("title", node.title)
                put("subtitle", node.subtitle)
                put("nodeType", node.nodeType)
                put("categoryLabel", NodeCategory.fromString(node.nodeType).label)
                put("eraTag", node.eraTag)
                put("status", node.status)
                put("color", accentHex)
                put("shape", shape)
                put("initials", initials)
                put("degree", degree)
            }
        )
    }

    val linksArray = JSONArray()
    validLinks.forEach { link ->
        val edgeColor = linkCategoryColor(link.relationType).toCssHex()
        linksArray.put(
            JSONObject().apply {
                put("id", link.id)
                put("source", link.sourceNodeId)
                put("target", link.targetNodeId)
                put("label", link.relationLabel.ifBlank { link.relationType })
                put("relationType", link.relationType)
                put("color", edgeColor)
            }
        )
    }

    return JSONObject().apply {
        put("nodes", nodesArray)
        put("links", linksArray)
        put("selectedNodeId", selectedNodeId ?: "")
        put("linkingSourceNodeId", linkingSourceNodeId ?: "")
        put("highlightedNodeType", highlightedNodeType ?: "")
        put("showEdgeLabels", showEdgeLabels)
    }.toString()
}

private val D3_NETWORK_GRAPH_HTML: String = """
<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="utf-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no" />
  <style>
    * { box-sizing: border-box; -webkit-tap-highlight-color: transparent; user-select: none; }
    html, body {
      margin: 0;
      padding: 0;
      width: 100%;
      height: 100%;
      overflow: hidden;
      background: radial-gradient(circle at 50% 42%, #191B2D 0%, #0C0D16 68%, #07080F 100%);
      font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
      color: #F4EFE6;
    }
    #graph-root {
      width: 100%;
      height: 100%;
      position: relative;
    }
    svg {
      width: 100%;
      height: 100%;
      display: block;
      touch-action: none;
    }
    .grid-dot { fill: rgba(154, 163, 189, 0.14); }
    .edge-path {
      fill: none;
      stroke-linecap: round;
      transition: opacity 180ms ease, stroke-width 180ms ease;
    }
    .edge-hit {
      fill: none;
      stroke: transparent;
      stroke-width: 18;
      cursor: pointer;
    }
    .edge-label-pill {
      fill: rgba(13, 15, 26, 0.92);
      stroke-width: 1;
      rx: 6;
      ry: 6;
      cursor: pointer;
    }
    .edge-label-text {
      font-size: 10px;
      font-weight: 600;
      fill: #E8E3D9;
      text-anchor: middle;
      dominant-baseline: central;
      pointer-events: none;
    }
    .node-group {
      cursor: grab;
      transition: opacity 180ms ease;
    }
    .node-group:active { cursor: grabbing; }
    .node-title {
      font-size: 11.5px;
      font-weight: 700;
      fill: #F7F3EA;
      text-anchor: middle;
      paint-order: stroke;
      stroke: rgba(8, 9, 16, 0.92);
      stroke-width: 3.2px;
      stroke-linejoin: round;
      pointer-events: none;
    }
    .node-sub {
      font-size: 9px;
      font-weight: 600;
      fill: #A5AFC7;
      text-anchor: middle;
      letter-spacing: 0.4px;
      pointer-events: none;
    }
    .node-initials {
      font-size: 12px;
      font-weight: 800;
      fill: #F9F6EE;
      text-anchor: middle;
      dominant-baseline: central;
      pointer-events: none;
    }
    #engine-badge {
      position: absolute;
      left: 12px;
      bottom: 10px;
      padding: 4px 8px;
      border-radius: 8px;
      background: rgba(19, 21, 35, 0.85);
      border: 1px solid rgba(212, 175, 55, 0.35);
      font-size: 10px;
      color: #D4AF37;
      letter-spacing: 0.3px;
      pointer-events: none;
    }
  </style>
  <script src="https://cdn.jsdelivr.net/npm/d3@7.9.0/dist/d3.min.js"></script>
</head>
<body>
  <div id="graph-root">
    <svg id="lore-svg"></svg>
    <div id="engine-badge">D3.js Force Network</div>
  </div>
  <script>
    (function() {
      var svgEl = document.getElementById('lore-svg');
      var badgeEl = document.getElementById('engine-badge');
      var latestPayload = null;
      var positionMemory = {};
      var simulation = null;
      var zoomBehavior = null;
      var rootG = null;
      var svgSel = null;
      var currentTransform = null;

      function sendAction(path) {
        try {
          window.location.href = 'loregraph://' + path;
        } catch (e) {}
      }

      function hexPath(r) {
        var pts = [];
        for (var i = 0; i < 6; i++) {
          var angle = (Math.PI / 3) * i - Math.PI / 6;
          pts.push((r * Math.cos(angle)).toFixed(2) + ',' + (r * Math.sin(angle)).toFixed(2));
        }
        return pts.join(' ');
      }

      function computeCurvedEdgePath(d) {
        var sx = d.source.x || 0, sy = d.source.y || 0;
        var tx = d.target.x || 0, ty = d.target.y || 0;
        var dx = tx - sx, dy = ty - sy;
        var dist = Math.sqrt(dx * dx + dy * dy) || 1;
        var targetR = (d.target.radius || 22) + 8;
        var sourceR = (d.source.radius || 22) + 4;
        var ux = dx / dist, uy = dy / dist;
        var x1 = sx + ux * sourceR;
        var y1 = sy + uy * sourceR;
        var x2 = tx - ux * targetR;
        var y2 = ty - uy * targetR;
        var curveOffset = (d.curveIndex || 0) * 32;
        var mx = (x1 + x2) / 2 - uy * curveOffset;
        var my = (y1 + y2) / 2 + ux * curveOffset;
        return {
          path: 'M' + x1.toFixed(1) + ',' + y1.toFixed(1) + ' Q' + mx.toFixed(1) + ',' + my.toFixed(1) + ' ' + x2.toFixed(1) + ',' + y2.toFixed(1),
          labelX: 0.25 * x1 + 0.5 * mx + 0.25 * x2,
          labelY: 0.25 * y1 + 0.5 * my + 0.25 * y2
        };
      }

      function renderWithD3(payload) {
        badgeEl.textContent = 'D3.js v' + (d3.version || '7') + ' Force Graph • ' + payload.nodes.length + ' Nodes • ' + payload.links.length + ' Links';
        var width = svgEl.clientWidth || window.innerWidth || 400;
        var height = svgEl.clientHeight || window.innerHeight || 600;

        if (simulation) {
          simulation.stop();
          simulation = null;
        }

        svgSel = d3.select(svgEl);
        svgSel.selectAll('*').remove();

        var defs = svgSel.append('defs');

        // Soft glow filter for selected & character/plot nodes
        var glow = defs.append('filter').attr('id', 'node-glow').attr('x', '-40%').attr('y', '-40%').attr('width', '180%').attr('height', '180%');
        glow.append('feGaussianBlur').attr('stdDeviation', '3.5').attr('result', 'coloredBlur');
        var merge = glow.append('feMerge');
        merge.append('feMergeNode').attr('in', 'coloredBlur');
        merge.append('feMergeNode').attr('in', 'SourceGraphic');

        // Subtle astrolabe dot-grid background pattern
        var pattern = defs.append('pattern')
          .attr('id', 'dot-grid')
          .attr('width', 28)
          .attr('height', 28)
          .attr('patternUnits', 'userSpaceOnUse');
        pattern.append('circle').attr('cx', 14).attr('cy', 14).attr('r', 1.1).attr('class', 'grid-dot');

        svgSel.append('rect')
          .attr('width', '100%')
          .attr('height', '100%')
          .attr('fill', 'url(#dot-grid)')
          .on('click', function() {
            sendAction('clear');
          });

        // Directional arrowheads per link color
        var uniqueColors = Array.from(new Set(payload.links.map(function(l) { return l.color || '#D4AF37'; })));
        uniqueColors.forEach(function(hex, idx) {
          var markerId = 'arrow-' + idx;
          defs.append('marker')
            .attr('id', markerId)
            .attr('viewBox', '0 -5 10 10')
            .attr('refX', 8)
            .attr('refY', 0)
            .attr('markerWidth', 6.5)
            .attr('markerHeight', 6.5)
            .attr('orient', 'auto')
            .append('path')
            .attr('d', 'M0,-4.5L10,0L0,4.5Z')
            .attr('fill', hex);
        });
        var colorToMarker = {};
        uniqueColors.forEach(function(hex, idx) { colorToMarker[hex] = 'url(#arrow-' + idx + ')'; });

        rootG = svgSel.append('g').attr('class', 'zoom-layer');

        zoomBehavior = d3.zoom()
          .scaleExtent([0.28, 3.2])
          .on('zoom', function(event) {
            currentTransform = event.transform;
            rootG.attr('transform', event.transform);
          });

        svgSel.call(zoomBehavior);
        if (currentTransform) {
          svgSel.call(zoomBehavior.transform, currentTransform);
        }

        // Prepare simulation nodes (preserving previously dragged/settled positions)
        var allPositionsKnown = payload.nodes.length > 0 && payload.nodes.every(function(n) { return !!positionMemory[n.id]; });
        var simNodes = payload.nodes.map(function(n, idx) {
          var prev = positionMemory[n.id];
          var radius = Math.min(30, 19 + Math.min(n.degree || 0, 6) * 1.8);
          var angle = (idx / Math.max(1, payload.nodes.length)) * Math.PI * 2;
          var ring = Math.min(width, height) * 0.28;
          return Object.assign({}, n, {
            radius: radius,
            x: prev ? prev.x : width / 2 + Math.cos(angle) * ring,
            y: prev ? prev.y : height / 2 + Math.sin(angle) * ring,
            fx: prev && prev.pinned ? prev.x : null,
            fy: prev && prev.pinned ? prev.y : null
          });
        });

        // Compute parallel edge offsets so multiple connections between the same pair don't collide
        var pairCounts = {};
        var simLinks = payload.links.map(function(l) {
          var key = l.source < l.target ? (l.source + '::' + l.target) : (l.target + '::' + l.source);
          var count = pairCounts[key] || 0;
          pairCounts[key] = count + 1;
          var curveIndex = count === 0 ? 0 : (count % 2 === 1 ? Math.ceil(count / 2) : -Math.ceil(count / 2));
          return Object.assign({}, l, { curveIndex: curveIndex });
        });

        // Build adjacency & type-highlight sets for focused visual scanning
        var selectedId = payload.selectedNodeId || '';
        var linkingSourceId = payload.linkingSourceNodeId || '';
        var highlightedType = payload.highlightedNodeType || '';
        var nodeTypeById = {};
        simNodes.forEach(function(n) { nodeTypeById[n.id] = n.nodeType || ''; });
        var neighbors = new Set();
        if (selectedId) {
          neighbors.add(selectedId);
          simLinks.forEach(function(l) {
            if (l.source === selectedId) neighbors.add(l.target);
            if (l.target === selectedId) neighbors.add(l.source);
          });
        }

        var linkGroup = rootG.append('g').attr('class', 'links-layer');
        var edgeGroups = linkGroup.selectAll('g.edge-group')
          .data(simLinks, function(d) { return d.id; })
          .enter()
          .append('g')
          .attr('class', 'edge-group');

        var edgePaths = edgeGroups.append('path')
          .attr('class', 'edge-path')
          .attr('stroke', function(d) { return d.color || '#D4AF37'; })
          .attr('stroke-width', function(d) {
            var highlighted = selectedId && (d.source === selectedId || d.target === selectedId);
            return highlighted ? 2.8 : 1.9;
          })
          .attr('opacity', function(d) {
            if (selectedId) {
              return (d.source === selectedId || d.target === selectedId) ? 1.0 : 0.16;
            }
            if (highlightedType) {
              var touchesType = nodeTypeById[d.source] === highlightedType || nodeTypeById[d.target] === highlightedType;
              return touchesType ? 0.92 : 0.14;
            }
            return 0.84;
          })
          .attr('marker-end', function(d) { return colorToMarker[d.color || '#D4AF37'] || ''; });

        edgeGroups.append('path')
          .attr('class', 'edge-hit')
          .on('click', function(event, d) {
            event.stopPropagation();
            sendAction('link/' + encodeURIComponent(d.id));
          });

        var labelGroup = rootG.append('g')
          .attr('class', 'labels-layer')
          .style('display', payload.showEdgeLabels ? 'inline' : 'none');

        var edgeLabels = labelGroup.selectAll('g.edge-label-group')
          .data(simLinks, function(d) { return d.id; })
          .enter()
          .append('g')
          .attr('class', 'edge-label-group')
          .attr('opacity', function(d) {
            if (selectedId) {
              return (d.source === selectedId || d.target === selectedId) ? 1.0 : 0.14;
            }
            if (highlightedType) {
              var touchesType = nodeTypeById[d.source] === highlightedType || nodeTypeById[d.target] === highlightedType;
              return touchesType ? 0.96 : 0.12;
            }
            return 0.94;
          })
          .on('click', function(event, d) {
            event.stopPropagation();
            sendAction('link/' + encodeURIComponent(d.id));
          });

        edgeLabels.append('rect')
          .attr('class', 'edge-label-pill')
          .attr('stroke', function(d) { return d.color || '#D4AF37'; })
          .attr('height', 18)
          .attr('y', -9)
          .attr('width', function(d) { return Math.max(46, Math.min(148, (d.label || '').length * 6.1 + 16)); })
          .attr('x', function(d) { return -Math.max(46, Math.min(148, (d.label || '').length * 6.1 + 16)) / 2; });

        edgeLabels.append('text')
          .attr('class', 'edge-label-text')
          .text(function(d) {
            var lbl = d.label || '';
            return lbl.length > 22 ? lbl.slice(0, 21) + '…' : lbl;
          });

        // Node Layer
        var nodeGroup = rootG.append('g').attr('class', 'nodes-layer');
        var nodeEls = nodeGroup.selectAll('g.node-group')
          .data(simNodes, function(d) { return d.id; })
          .enter()
          .append('g')
          .attr('class', 'node-group')
          .attr('opacity', function(d) {
            if (selectedId) {
              return neighbors.has(d.id) ? 1.0 : 0.24;
            }
            if (highlightedType) {
              return d.nodeType === highlightedType ? 1.0 : 0.2;
            }
            return 1.0;
          })
          .on('click', function(event, d) {
            event.stopPropagation();
            sendAction('node/' + encodeURIComponent(d.id));
          });

        // Outer aura ring for selected / linking / type-highlighted nodes
        nodeEls.each(function(d) {
          var g = d3.select(this);
          var isSelected = d.id === selectedId;
          var isLinkingSrc = d.id === linkingSourceId;
          var isTypeHighlighted = highlightedType && d.nodeType === highlightedType;
          var r = d.radius || 22;

          if (isSelected || isLinkingSrc) {
            g.append('circle')
              .attr('r', r + 8)
              .attr('fill', 'none')
              .attr('stroke', isLinkingSrc ? '#3DD68C' : '#D4AF37')
              .attr('stroke-width', 2.4)
              .attr('stroke-dasharray', isLinkingSrc ? '4,3' : null)
              .attr('filter', 'url(#node-glow)');
          }

          if (d.shape === 'diamond') {
            var side = r * 1.48;
            g.append('rect')
              .attr('x', -side / 2)
              .attr('y', -side / 2)
              .attr('width', side)
              .attr('height', side)
              .attr('rx', 5)
              .attr('transform', 'rotate(45)')
              .attr('fill', '#17192B')
              .attr('stroke', d.color)
              .attr('stroke-width', (isSelected || isTypeHighlighted) ? 3.2 : 2.2)
              .attr('filter', (isSelected || isTypeHighlighted) ? 'url(#node-glow)' : null);
            g.append('rect')
              .attr('x', -(side - 7) / 2)
              .attr('y', -(side - 7) / 2)
              .attr('width', side - 7)
              .attr('height', side - 7)
              .attr('rx', 3)
              .attr('transform', 'rotate(45)')
              .attr('fill', d.color)
              .attr('fill-opacity', 0.28);
          } else if (d.shape === 'square') {
            // Location crisp square badge
            var sq = r * 1.7;
            g.append('rect')
              .attr('x', -sq / 2)
              .attr('y', -sq / 2)
              .attr('width', sq)
              .attr('height', sq)
              .attr('rx', 5)
              .attr('fill', '#17192B')
              .attr('stroke', d.color)
              .attr('stroke-width', (isSelected || isTypeHighlighted) ? 3.2 : 2.2)
              .attr('filter', (isSelected || isTypeHighlighted) ? 'url(#node-glow)' : null);
            g.append('rect')
              .attr('x', -(sq - 7) / 2)
              .attr('y', -(sq - 7) / 2)
              .attr('width', sq - 7)
              .attr('height', sq - 7)
              .attr('rx', 3)
              .attr('fill', d.color)
              .attr('fill-opacity', 0.28);
          } else if (d.shape === 'hexagon') {
            g.append('polygon')
              .attr('points', hexPath(r + 2))
              .attr('fill', '#17192B')
              .attr('stroke', d.color)
              .attr('stroke-width', (isSelected || isTypeHighlighted) ? 3.2 : 2.2)
              .attr('filter', (isSelected || isTypeHighlighted) ? 'url(#node-glow)' : null);
            g.append('polygon')
              .attr('points', hexPath(r - 3))
              .attr('fill', d.color)
              .attr('fill-opacity', 0.26);
          } else if (d.shape === 'rounded') {
            var box = r * 1.72;
            g.append('rect')
              .attr('x', -box / 2)
              .attr('y', -box / 2)
              .attr('width', box)
              .attr('height', box)
              .attr('rx', 9)
              .attr('fill', '#17192B')
              .attr('stroke', d.color)
              .attr('stroke-width', (isSelected || isTypeHighlighted) ? 3.2 : 2.2)
              .attr('filter', (isSelected || isTypeHighlighted) ? 'url(#node-glow)' : null);
            g.append('rect')
              .attr('x', -(box - 7) / 2)
              .attr('y', -(box - 7) / 2)
              .attr('width', box - 7)
              .attr('height', box - 7)
              .attr('rx', 6)
              .attr('fill', d.color)
              .attr('fill-opacity', 0.26);
          } else {
            // Character circular portrait node
            g.append('circle')
              .attr('r', r)
              .attr('fill', '#17192B')
              .attr('stroke', d.color)
              .attr('stroke-width', (isSelected || isTypeHighlighted) ? 3.2 : 2.3)
              .attr('filter', (isSelected || isTypeHighlighted) ? 'url(#node-glow)' : null);
            g.append('circle')
              .attr('r', r - 4)
              .attr('fill', d.color)
              .attr('fill-opacity', 0.28);
          }

          g.append('text')
            .attr('class', 'node-initials')
            .text(d.initials || '?');

          g.append('text')
            .attr('class', 'node-title')
            .attr('y', r + 15)
            .text(d.title.length > 20 ? d.title.slice(0, 19) + '…' : d.title);

          g.append('text')
            .attr('class', 'node-sub')
            .attr('y', r + 27)
            .text((d.categoryLabel || '').toUpperCase() + (d.degree > 0 ? ' • ' + d.degree : ''));
        });

        // D3 Drag with physics re-heat & pinning
        var dragHandler = d3.drag()
          .on('start', function(event, d) {
            if (!event.active && simulation) simulation.alphaTarget(0.28).restart();
            d.fx = d.x;
            d.fy = d.y;
          })
          .on('drag', function(event, d) {
            d.fx = event.x;
            d.fy = event.y;
          })
          .on('end', function(event, d) {
            if (!event.active && simulation) simulation.alphaTarget(0);
            positionMemory[d.id] = { x: d.x, y: d.y, pinned: true };
          });

        nodeEls.call(dragHandler);

        // D3 Force Simulation (gentle alpha when re-coloring existing nodes to avoid jarring jumps)
        simulation = d3.forceSimulation(simNodes)
          .alpha(allPositionsKnown ? 0.06 : 0.85)
          .force('link', d3.forceLink(simLinks).id(function(d) { return d.id; }).distance(150).strength(0.62))
          .force('charge', d3.forceManyBody().strength(-460))
          .force('center', d3.forceCenter(width / 2, height / 2))
          .force('collide', d3.forceCollide().radius(function(d) { return (d.radius || 22) + 30; }))
          .force('x', d3.forceX(width / 2).strength(0.055))
          .force('y', d3.forceY(height / 2).strength(0.055))
          .on('tick', function() {
            edgeGroups.each(function(d) {
              var geom = computeCurvedEdgePath(d);
              d._labelX = geom.labelX;
              d._labelY = geom.labelY;
              d3.select(this).select('.edge-path').attr('d', geom.path);
              d3.select(this).select('.edge-hit').attr('d', geom.path);
            });
            edgeLabels.attr('transform', function(d) {
              return 'translate(' + (d._labelX || 0).toFixed(1) + ',' + (d._labelY || 0).toFixed(1) + ')';
            });
            nodeEls.attr('transform', function(d) {
              positionMemory[d.id] = {
                x: d.x,
                y: d.y,
                pinned: positionMemory[d.id] ? positionMemory[d.id].pinned : false
              };
              return 'translate(' + (d.x || 0).toFixed(1) + ',' + (d.y || 0).toFixed(1) + ')';
            });
          });
      }

      // Offline fallback force renderer if D3 CDN is unreachable
      function renderOfflineFallback(payload) {
        badgeEl.textContent = 'Offline SVG Force Graph • ' + payload.nodes.length + ' Nodes • ' + payload.links.length + ' Links';
        var width = svgEl.clientWidth || window.innerWidth || 400;
        var height = svgEl.clientHeight || window.innerHeight || 600;
        svgEl.innerHTML = '';
        var ns = 'http://www.w3.org/2000/svg';
        var nodeMap = {};
        var count = Math.max(1, payload.nodes.length);
        var radius = Math.min(width, height) * 0.32;
        payload.nodes.forEach(function(n, idx) {
          var a = (idx / count) * Math.PI * 2;
          nodeMap[n.id] = Object.assign({}, n, {
            x: width / 2 + Math.cos(a) * radius,
            y: height / 2 + Math.sin(a) * radius
          });
        });

        payload.links.forEach(function(l) {
          var s = nodeMap[l.source], t = nodeMap[l.target];
          if (!s || !t) return;
          var line = document.createElementNS(ns, 'line');
          line.setAttribute('x1', s.x); line.setAttribute('y1', s.y);
          line.setAttribute('x2', t.x); line.setAttribute('y2', t.y);
          line.setAttribute('stroke', l.color || '#D4AF37');
          line.setAttribute('stroke-width', '2');
          line.addEventListener('click', function() { sendAction('link/' + encodeURIComponent(l.id)); });
          svgEl.appendChild(line);
        });

        payload.nodes.forEach(function(n) {
          var p = nodeMap[n.id];
          var g = document.createElementNS(ns, 'g');
          g.setAttribute('transform', 'translate(' + p.x + ',' + p.y + ')');
          var c = document.createElementNS(ns, 'circle');
          c.setAttribute('r', '22');
          c.setAttribute('fill', '#17192B');
          c.setAttribute('stroke', p.color || '#5CE1E6');
          c.setAttribute('stroke-width', '2.5');
          g.appendChild(c);
          var txt = document.createElementNS(ns, 'text');
          txt.setAttribute('y', '36');
          txt.setAttribute('class', 'node-title');
          txt.textContent = p.title;
          g.appendChild(txt);
          g.addEventListener('click', function() { sendAction('node/' + encodeURIComponent(p.id)); });
          svgEl.appendChild(g);
        });
      }

      var reportedOffline = false
      window.updateLoreGraph = function(payloadJson) {
        try {
          latestPayload = typeof payloadJson === 'string' ? JSON.parse(payloadJson) : payloadJson;
          if (typeof d3 !== 'undefined') {
            reportedOffline = false;
            renderWithD3(latestPayload);
            sendAction('d3-ready');
          } else {
            renderOfflineFallback(latestPayload);
            if (!reportedOffline) {
              reportedOffline = true;
              sendAction('d3-offline');
            }
          }
        } catch (err) {
          badgeEl.textContent = 'Graph Render Error: ' + err.message;
        }
      };

      window.d3ReheatSimulation = function() {
        if (simulation) {
          simulation.alpha(0.85).restart();
        }
      };

      window.d3UnpinAll = function() {
        Object.keys(positionMemory).forEach(function(id) {
          positionMemory[id].pinned = false;
        });
        if (simulation) {
          simulation.nodes().forEach(function(n) { n.fx = null; n.fy = null; });
          simulation.alpha(0.8).restart();
        }
      };

      window.d3ZoomIn = function() {
        if (svgSel && zoomBehavior) {
          svgSel.transition().duration(200).call(zoomBehavior.scaleBy, 1.25);
        }
      };

      window.d3ZoomOut = function() {
        if (svgSel && zoomBehavior) {
          svgSel.transition().duration(200).call(zoomBehavior.scaleBy, 0.8);
        }
      };

      window.d3ZoomToFit = function() {
        if (!svgSel || !zoomBehavior || !rootG) return;
        var bounds = rootG.node().getBBox();
        if (!bounds || bounds.width === 0 || bounds.height === 0) return;
        var fullWidth = svgEl.clientWidth || window.innerWidth || 400;
        var fullHeight = svgEl.clientHeight || window.innerHeight || 600;
        var scale = Math.min(1.6, Math.max(0.35, 0.82 / Math.max(bounds.width / fullWidth, bounds.height / fullHeight)));
        var midX = bounds.x + bounds.width / 2;
        var midY = bounds.y + bounds.height / 2;
        var tx = fullWidth / 2 - scale * midX;
        var ty = fullHeight / 2 - scale * midY;
        var transform = d3.zoomIdentity.translate(tx, ty).scale(scale);
        svgSel.transition().duration(320).call(zoomBehavior.transform, transform);
      };

      window.d3ToggleLabels = function(show) {
        if (svgSel) {
          svgSel.select('.labels-layer').style('display', show ? 'inline' : 'none');
        }
      };

      window.addEventListener('resize', function() {
        if (latestPayload) {
          window.updateLoreGraph(latestPayload);
        }
      });
    })();
  </script>
</body>
</html>
""".trimIndent()

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun D3LoreNetworkGraph(
    nodes: List<LoreNode>,
    links: List<LoreLink>,
    selectedNodeId: String?,
    linkingSourceNodeId: String?,
    categoryColorOverrides: Map<NodeCategory, String> = emptyMap(),
    onSelectNode: (String?) -> Unit,
    onStartLinkFromNode: (String?) -> Unit,
    onCompleteLinkToNode: (String, String) -> Unit,
    onEditNode: (LoreNode) -> Unit,
    onEditLink: (LoreLink) -> Unit,
    onOpenWikiArticle: (LoreNode) -> Unit,
    onChatConsistencyForNode: (LoreNode) -> Unit,
    onCreateFirstNode: () -> Unit,
    onAssignCategoryColor: (NodeCategory, String) -> Unit = { _, _ -> },
    onApplyCategoryColorPreset: (String, Map<NodeCategory, String>) -> Unit = { _, _ -> },
    onResetCategoryColors: () -> Unit = {},
    onUpdateNodeColor: (LoreNode, String) -> Unit = { _, _ -> },
    onSwitchToCanvasEditor: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var activeFilter by remember { mutableStateOf(D3GraphNodeFilter.ALL) }
    var highlightedCategory by remember { mutableStateOf<NodeCategory?>(null) }
    var showColorCodingSheet by remember { mutableStateOf(false) }
    var colorSheetInitialCategory by remember { mutableStateOf(NodeCategory.CHARACTER) }
    var isMetadataPanelCollapsed by remember { mutableStateOf(false) }
    var showEdgeLabels by remember { mutableStateOf(true) }
    var isWebViewPageReady by remember { mutableStateOf(false) }
    var isD3CdnUnavailable by remember { mutableStateOf(!isNetworkAvailable(context)) }

    LaunchedEffect(selectedNodeId) {
        if (selectedNodeId != null) {
            isMetadataPanelCollapsed = false
        }
    }

    val filteredNodes = remember(nodes, activeFilter) {
        when (activeFilter) {
            D3GraphNodeFilter.ALL -> nodes
            D3GraphNodeFilter.CHARACTERS_AND_PLOT -> nodes.filter {
                it.category == NodeCategory.CHARACTER || it.category == NodeCategory.TIMELINE_EVENT
            }
            D3GraphNodeFilter.CHARACTERS_ONLY -> nodes.filter {
                it.category == NodeCategory.CHARACTER
            }
            D3GraphNodeFilter.PLOT_ONLY -> nodes.filter {
                it.category == NodeCategory.TIMELINE_EVENT
            }
            D3GraphNodeFilter.WORLD_AND_FACTIONS -> nodes.filter {
                it.category != NodeCategory.CHARACTER && it.category != NodeCategory.TIMELINE_EVENT
            }
        }
    }

    val filteredNodeIds = remember(filteredNodes) { filteredNodes.map { it.id }.toSet() }
    val filteredLinks = remember(links, filteredNodeIds) {
        links.filter { it.sourceNodeId in filteredNodeIds && it.targetNodeId in filteredNodeIds }
    }

    val latestLinks by rememberUpdatedState(links)
    val latestLinkingSourceId by rememberUpdatedState(linkingSourceNodeId)
    val latestOnSelectNode by rememberUpdatedState(onSelectNode)
    val latestOnCompleteLinkToNode by rememberUpdatedState(onCompleteLinkToNode)
    val latestOnEditLink by rememberUpdatedState(onEditLink)

    val payloadJson = remember(
        filteredNodes,
        filteredLinks,
        selectedNodeId,
        linkingSourceNodeId,
        highlightedCategory,
        showEdgeLabels,
        categoryColorOverrides
    ) {
        buildD3GraphPayloadJson(
            nodes = filteredNodes,
            links = filteredLinks,
            selectedNodeId = selectedNodeId,
            linkingSourceNodeId = linkingSourceNodeId,
            highlightedNodeType = highlightedCategory?.name,
            showEdgeLabels = showEdgeLabels,
            categoryColorOverrides = categoryColorOverrides
        )
    }

    val webView = remember {
        WebView(context).apply {
            setBackgroundColor(ObsidianNight.toArgb())
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.builtInZoomControls = false
            settings.displayZoomControls = false
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest?
                ): Boolean {
                    val uri = request?.url ?: return true
                    if (uri.scheme == "loregraph") {
                        val host = uri.host.orEmpty()
                        val rawId = uri.pathSegments.firstOrNull()?.let {
                            runCatching { URLDecoder.decode(it, "UTF-8") }.getOrDefault(it)
                        }
                        when (host) {
                            "node" -> {
                                if (!rawId.isNullOrBlank()) {
                                    val src = latestLinkingSourceId
                                    if (src != null && src != rawId) {
                                        latestOnCompleteLinkToNode(src, rawId)
                                    } else {
                                        latestOnSelectNode(rawId)
                                    }
                                }
                            }
                            "link" -> {
                                if (!rawId.isNullOrBlank()) {
                                    latestLinks.firstOrNull { it.id == rawId }?.let { matchedLink ->
                                        latestOnEditLink(matchedLink)
                                    }
                                }
                            }
                            "clear" -> {
                                latestOnSelectNode(null)
                            }
                            "d3-offline" -> {
                                isD3CdnUnavailable = true
                            }
                            "d3-ready" -> {
                                isD3CdnUnavailable = false
                            }
                        }
                        return true
                    }
                    // Block any external navigation inside the visualization canvas
                    return true
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    isWebViewPageReady = true
                }
            }
            loadDataWithBaseURL(
                "https://loreweaver.local/",
                D3_NETWORK_GRAPH_HTML,
                "text/html",
                "UTF-8",
                null
            )
        }
    }

    DisposableEffect(webView) {
        onDispose {
            webView.stopLoading()
            webView.destroy()
        }
    }

    LaunchedEffect(isWebViewPageReady, payloadJson) {
        if (isWebViewPageReady) {
            val quoted = JSONObject.quote(payloadJson)
            webView.evaluateJavascript("window.updateLoreGraph($quoted);", null)
        }
    }

    val selectedNode = remember(selectedNodeId, nodes) {
        nodes.firstOrNull { it.id == selectedNodeId }
    }
    val linkingSourceNode = remember(linkingSourceNodeId, nodes) {
        nodes.firstOrNull { it.id == linkingSourceNodeId }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianNight)
            .testTag("d3_lore_network_graph")
    ) {
        val isPanelOpen = selectedNode != null && !isMetadataPanelCollapsed
        val panelWidth = if (maxWidth >= 600.dp) 368.dp else (maxWidth * 0.88f).coerceIn(280.dp, 360.dp)
        // 1. Live Interactive D3.js WebView Canvas (kept mounted to preserve simulation & WebView parent)
        AndroidView(
            factory = { webView },
            modifier = Modifier.fillMaxSize()
        )

        if (filteredNodes.isEmpty()) {
            // Empty State Overlay
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ObsidianNight.copy(alpha = 0.94f))
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    color = DeepTwilightSurface,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, AstrolabeGold.copy(alpha = 0.45f)),
                    modifier = Modifier.widthIn(max = 380.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .clip(CircleShape)
                                .background(MeridianCyan.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Hub,
                                contentDescription = null,
                                tint = MeridianCyan,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Text(
                            text = if (nodes.isEmpty()) {
                                "Your D3 Lore Network Awaits"
                            } else {
                                "No Nodes Match \"${activeFilter.label}\""
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = ParchmentWhite,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (nodes.isEmpty()) {
                                "Add characters, plot events, and connections to explore them as an interactive force-directed D3 network graph."
                            } else {
                                "Switch back to All Lore or add a character/plot node to visualize it here."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedStarlight
                        )
                        if (nodes.isEmpty()) {
                            Button(
                                onClick = onCreateFirstNode,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = AstrolabeGold,
                                    contentColor = ObsidianNight
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("d3_create_first_node_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Add Character or Plot Node", fontWeight = FontWeight.Bold)
                            }
                        } else {
                            Button(
                                onClick = { activeFilter = D3GraphNodeFilter.ALL },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MeridianCyan,
                                    contentColor = ObsidianNight
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                            ) {
                                Text("Show All Lore Nodes", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        // 2. Top Filter & Shape Legend Bar
        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .padding(start = 12.dp, end = 12.dp, top = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Dedicated D3 Node Color-Coding Button
                val charDot = categoryColor(NodeCategory.CHARACTER.name, categoryColorOverrides)
                val locDot = categoryColor(NodeCategory.LOCATION.name, categoryColorOverrides)
                val plotDot = categoryColor(NodeCategory.TIMELINE_EVENT.name, categoryColorOverrides)
                Surface(
                    color = AstrolabeGold.copy(alpha = 0.18f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.2.dp, AstrolabeGold.copy(alpha = 0.78f)),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            colorSheetInitialCategory = highlightedCategory ?: NodeCategory.CHARACTER
                            showColorCodingSheet = true
                        }
                        .testTag("d3_open_color_coding_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Palette,
                            contentDescription = "Assign D3 Node Colors by Type",
                            tint = AstrolabeGold,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Node Colors",
                            style = MaterialTheme.typography.labelMedium,
                            color = ParchmentWhite,
                            fontWeight = FontWeight.Bold
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(charDot))
                            Box(modifier = Modifier.size(7.dp).clip(RoundedCornerShape(2.dp)).background(locDot))
                            Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(plotDot))
                        }
                    }
                }

                D3GraphNodeFilter.entries.forEach { filter ->
                    FilterChip(
                        selected = activeFilter == filter,
                        onClick = { activeFilter = filter },
                        label = { Text(filter.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = DeepTwilightSurface.copy(alpha = 0.92f),
                            labelColor = MutedStarlight,
                            selectedContainerColor = MeridianCyan.copy(alpha = 0.24f),
                            selectedLabelColor = MeridianCyan
                        ),
                        modifier = Modifier.testTag("d3_filter_${filter.name}")
                    )
                }

                FilterChip(
                    selected = showEdgeLabels,
                    onClick = {
                        showEdgeLabels = !showEdgeLabels
                        if (isWebViewPageReady) {
                            webView.evaluateJavascript("window.d3ToggleLabels($showEdgeLabels);", null)
                        }
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Label,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp)
                        )
                    },
                    label = { Text(if (showEdgeLabels) "Labels On" else "Labels Off") },
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = DeepTwilightSurface.copy(alpha = 0.92f),
                        labelColor = MutedStarlight,
                        selectedContainerColor = AstrolabeGold.copy(alpha = 0.22f),
                        selectedLabelColor = AstrolabeGold
                    ),
                    modifier = Modifier.testTag("d3_toggle_labels_chip")
                )
            }

            // Interactive Color-Coded Node Type Legend (tap to highlight type, tap swatch to recolor)
            val legendCategories = remember(filteredNodes) {
                val core = listOf(
                    NodeCategory.CHARACTER,
                    NodeCategory.LOCATION,
                    NodeCategory.TIMELINE_EVENT,
                    NodeCategory.FACTION,
                    NodeCategory.ARTIFACT
                )
                val populatedExtras = NodeCategory.entries.filter { cat ->
                    cat !in core && filteredNodes.any { it.category == cat }
                }
                core + populatedExtras
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                legendCategories.forEach { cat ->
                    val catColor = categoryColor(cat.name, categoryColorOverrides)
                    val count = filteredNodes.count { it.category == cat }
                    val isHighlighted = highlightedCategory == cat
                    Surface(
                        color = if (isHighlighted) {
                            catColor.copy(alpha = 0.26f)
                        } else {
                            DeepTwilightSurface.copy(alpha = 0.9f)
                        },
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(
                            width = if (isHighlighted) 1.6.dp else 1.dp,
                            color = if (isHighlighted) catColor else catColor.copy(alpha = 0.52f)
                        ),
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                highlightedCategory = if (isHighlighted) null else cat
                            }
                            .testTag("d3_legend_type_${cat.name}")
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 8.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                text = nodeCategoryShapeSymbol(cat),
                                style = MaterialTheme.typography.labelSmall,
                                color = catColor
                            )
                            Text(
                                text = "${cat.label} ($count)",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isHighlighted) ParchmentWhite else MutedStarlight,
                                fontWeight = if (isHighlighted) FontWeight.Bold else FontWeight.Medium
                            )
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .background(catColor.copy(alpha = 0.22f))
                                    .clickable {
                                        colorSheetInitialCategory = cat
                                        showColorCodingSheet = true
                                    }
                                    .testTag("d3_legend_recolor_${cat.name}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Palette,
                                    contentDescription = "Change ${cat.label} Color",
                                    tint = catColor,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Offline / CDN Unavailable Resilience Banner with 1-Tap Switch to Pure-Compose JGraphT Canvas
            AnimatedVisibility(visible = isD3CdnUnavailable) {
                Surface(
                    color = DeepTwilightSurface.copy(alpha = 0.96f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.2.dp, AstrolabeGold.copy(alpha = 0.8f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("d3_offline_fallback_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CloudOff,
                            contentDescription = "Offline Mode Graph Fallback",
                            tint = AstrolabeGold,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "D3.js CDN unavailable offline",
                                style = MaterialTheme.typography.labelMedium,
                                color = ParchmentWhite,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Showing static SVG preview. Switch to native Canvas Editor for full offline JGraphT physics & dragging.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MutedStarlight
                            )
                        }
                        Button(
                            onClick = onSwitchToCanvasEditor,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AstrolabeGold,
                                contentColor = ObsidianNight
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .heightIn(min = 40.dp)
                                .testTag("d3_switch_offline_canvas_button")
                        ) {
                            Text("Offline Canvas", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }

            // Active Linking Banner if connecting two nodes inside D3
            AnimatedVisibility(visible = linkingSourceNode != null) {
                if (linkingSourceNode != null) {
                    Surface(
                        color = ConcordatEmerald.copy(alpha = 0.18f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, ConcordatEmerald),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Connecting from \"${linkingSourceNode.title}\" — tap any target node in the D3 graph",
                                style = MaterialTheme.typography.labelSmall,
                                color = ConcordatEmerald,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { onStartLinkFromNode(null) },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Cancel linking",
                                    tint = ConcordatEmerald,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. Floating D3 Physics & Zoom Control Rail (hidden while right side-panel is expanded)
        if (filteredNodes.isNotEmpty() && !isPanelOpen) {
            Surface(
                color = DeepTwilightSurface.copy(alpha = 0.92f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, GlassBorderSubtle),
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 10.dp)
            ) {
                Column(
                    modifier = Modifier.padding(4.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    IconButton(
                        onClick = { webView.evaluateJavascript("window.d3ZoomIn();", null) },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("d3_zoom_in_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.ZoomIn,
                            contentDescription = "Zoom In D3 Graph",
                            tint = ParchmentWhite,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = { webView.evaluateJavascript("window.d3ZoomOut();", null) },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("d3_zoom_out_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.ZoomOut,
                            contentDescription = "Zoom Out D3 Graph",
                            tint = ParchmentWhite,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = { webView.evaluateJavascript("window.d3ZoomToFit();", null) },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("d3_zoom_fit_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.CenterFocusStrong,
                            contentDescription = "Fit Graph to Screen",
                            tint = AstrolabeGold,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = { webView.evaluateJavascript("window.d3UnpinAll();", null) },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("d3_reheat_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Unpin & Re-run D3 Force Simulation",
                            tint = MeridianCyan,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        // 4A. Compact Re-open Metadata Pill when user minimizes side-panel to peek at the D3 graph
        AnimatedVisibility(
            visible = selectedNode != null && isMetadataPanelCollapsed,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 12.dp, bottom = 36.dp)
        ) {
            if (selectedNode != null) {
                val accent = resolveNodeColor(selectedNode, categoryColorOverrides)
                val linkCount = links.count {
                    it.sourceNodeId == selectedNode.id || it.targetNodeId == selectedNode.id
                }
                Surface(
                    color = ElevatedCodexCard.copy(alpha = 0.96f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.2.dp, accent.copy(alpha = 0.78f)),
                    tonalElevation = 8.dp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { isMetadataPanelCollapsed = false }
                        .testTag("d3_reopen_metadata_panel_chip")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "Expand Node Details Side Panel",
                            tint = accent,
                            modifier = Modifier.size(18.dp)
                        )
                        Column {
                            Text(
                                text = selectedNode.title,
                                style = MaterialTheme.typography.labelLarge,
                                color = ParchmentWhite,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "View full lore & $linkCount ${if (linkCount == 1) "link" else "links"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = accent
                            )
                        }
                    }
                }
            }
        }

        // 4B. Scrim behind overlay side-panel on compact widths so tapping outside dismisses cleanly
        AnimatedVisibility(
            visible = isPanelOpen && maxWidth < 600.dp,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ObsidianNight.copy(alpha = 0.42f))
                    .clickable { onSelectNode(null) }
                    .testTag("d3_side_panel_scrim")
            )
        }

        // 4C. Selected Node Metadata Overlay Side-Panel (Right Edge)
        AnimatedVisibility(
            visible = isPanelOpen,
            enter = slideInHorizontally(initialOffsetX = { it }) + fadeIn(),
            exit = slideOutHorizontally(targetOffsetX = { it }) + fadeOut(),
            modifier = Modifier.align(Alignment.CenterEnd)
        ) {
            if (selectedNode != null) {
                D3NodeMetadataSidePanel(
                    selectedNode = selectedNode,
                    allNodes = nodes,
                    allLinks = links,
                    categoryColorOverrides = categoryColorOverrides,
                    onClose = { onSelectNode(null) },
                    onCollapseToGraph = { isMetadataPanelCollapsed = true },
                    onSelectConnectedNode = { neighborId -> onSelectNode(neighborId) },
                    onStartLinkFromNode = { srcId ->
                        isMetadataPanelCollapsed = true
                        onStartLinkFromNode(srcId)
                    },
                    onEditNode = onEditNode,
                    onEditLink = onEditLink,
                    onOpenWikiArticle = onOpenWikiArticle,
                    onChatConsistencyForNode = onChatConsistencyForNode,
                    onAssignCategoryColor = onAssignCategoryColor,
                    onOpenColorStudio = { cat ->
                        colorSheetInitialCategory = cat
                        showColorCodingSheet = true
                    },
                    modifier = Modifier.width(panelWidth)
                )
            }
        }

        // 5. D3 Node Color-Coding Studio Bottom Sheet
        if (showColorCodingSheet) {
            D3NodeColorCodingSheet(
                nodes = nodes,
                categoryColorOverrides = categoryColorOverrides,
                initialCategory = colorSheetInitialCategory,
                onAssignCategoryColor = onAssignCategoryColor,
                onApplyPreset = onApplyCategoryColorPreset,
                onResetDefaultColors = onResetCategoryColors,
                onDismiss = { showColorCodingSheet = false }
            )
        }
    }
}
