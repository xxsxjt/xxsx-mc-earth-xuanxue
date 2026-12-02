package com.xxsx.earth.xuanxue;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.Reader;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Map.Entry;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.neoforge.event.AddServerReloadListenersEvent;

public final class SpellGraphLoader implements ResourceManagerReloadListener {
   private static final FileToIdConverter LISTER = FileToIdConverter.json("spell_graph");
   private static final double MAX_NODE_COST = 1000.0;
   private static final int MAX_NODES = 64;
   private static volatile Map<Identifier, SpellGraph> loaded = Map.of();

   public static void register(AddServerReloadListenersEvent event) {
      event.addListener(XuanhuanEarth.id("spell_graph"), new SpellGraphLoader());
   }

   public static Map<Identifier, SpellGraph> loaded() {
      return loaded;
   }

   public static SpellGraph find(String id) {
      Identifier key = Identifier.tryParse(id);
      if (key == null) {
         return null;
      } else {
         SpellGraph data = loaded.get(key);
         return data != null ? data : SpellCatalog.graphs().get(id);
      }
   }

   @Override
   public void onResourceManagerReload(ResourceManager resourceManager) {
      Map<Identifier, SpellGraph> parsed = new LinkedHashMap<>();

      for (Entry<Identifier, Resource> entry : LISTER.listMatchingResourcesFromNamespace(resourceManager, "earth_xuanxue").entrySet()) {
         Identifier fileId = LISTER.fileToId(entry.getKey());

         try (Reader reader = entry.getValue().openAsReader()) {
            SpellGraph graph = parse(fileId, JsonParser.parseReader(reader).getAsJsonObject());
            SpellGraph.Validation validation = graph.validate();
            if (validation.valid()) {
               parsed.put(fileId, graph);
            } else {
               XuanhuanEarth.LOGGER.error("Rejected spell graph {}: {} ({})", fileId, validation.errorCode(), validation.message());
            }
         } catch (Exception var11) {
            XuanhuanEarth.LOGGER.error("Invalid spell graph definition {}", fileId, var11);
         }
      }

      loaded = Map.copyOf(parsed);
      XuanhuanEarth.LOGGER.info("Loaded {} spell graph definitions", loaded.size());
   }

   private static SpellGraph parse(Identifier fileId, JsonObject json) {
      String declaredId = requireString(json, "id");
      if (!declaredId.equals(fileId.toString())) {
         throw new IllegalArgumentException("id " + declaredId + " does not match file " + fileId);
      } else {
         List<SpellSource> sources = new ArrayList<>();

         for (JsonElement element : requireArray(json, "sources")) {
            sources.add(SpellSource.valueOf(element.getAsString().toUpperCase(Locale.ROOT)));
         }

         List<SpellGraph.Node> nodes = new ArrayList<>();
         JsonArray nodeArray = requireArray(json, "nodes");
         if (nodeArray.size() > 64) {
            throw new IllegalArgumentException("graph exceeds 64 nodes");
         } else {
            for (JsonElement element : nodeArray) {
               if (!element.isJsonObject()) {
                  throw new IllegalArgumentException("node entries must be objects");
               }

               JsonObject node = element.getAsJsonObject();
               nodes.add(
                  new SpellGraph.Node(
                     SpellNode.valueOf(requireString(node, "kind").toUpperCase(Locale.ROOT)),
                     requireString(node, "input"),
                     boundedCost(node, "cost_aeu"),
                     boundedCost(node, "cost_mana")
                  )
               );
            }

            return new SpellGraph(declaredId, sources, nodes);
         }
      }
   }

   private static double boundedCost(JsonObject node, String key) {
      if (!node.has(key)) {
         return 0.0;
      } else {
         double value = node.get(key).getAsDouble();
         if (Double.isFinite(value) && !(value < 0.0) && !(value > 1000.0)) {
            return value;
         } else {
            throw new IllegalArgumentException(key + " must be within 0..1000.0");
         }
      }
   }

   private static JsonArray requireArray(JsonObject json, String key) {
      if (json.has(key) && json.get(key).isJsonArray()) {
         return json.getAsJsonArray(key);
      } else {
         throw new IllegalArgumentException("Missing array field: " + key);
      }
   }

   private static String requireString(JsonObject json, String key) {
      if (json.has(key) && json.get(key).isJsonPrimitive()) {
         String value = json.get(key).getAsString().trim();
         if (value.isEmpty()) {
            throw new IllegalArgumentException("Empty string field: " + key);
         } else {
            return value;
         }
      } else {
         throw new IllegalArgumentException("Missing string field: " + key);
      }
   }
}
