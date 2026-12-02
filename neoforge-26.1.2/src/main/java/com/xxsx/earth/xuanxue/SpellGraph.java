package com.xxsx.earth.xuanxue;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

public record SpellGraph(String id, List<SpellSource> sources, List<SpellGraph.Node> nodes) {
   public SpellGraph(String id, List<SpellSource> sources, List<SpellGraph.Node> nodes) {
      sources = List.copyOf(sources);
      nodes = List.copyOf(nodes);
      this.id = id;
      this.sources = sources;
      this.nodes = nodes;
   }

   public SpellGraph.Validation validate() {
      if (this.id != null && this.id.matches("[a-z0-9_.]+:[a-z0-9_./]+")) {
         if (this.sources.isEmpty()) {
            return SpellGraph.Validation.invalid("missing_source", "graph must declare at least one source");
         } else {
            Set<SpellSource> uniqueSources = new HashSet<>();

            for (SpellSource source : this.sources) {
               if (!uniqueSources.add(source)) {
                  return SpellGraph.Validation.invalid("duplicate_source", "source " + source + " is declared twice");
               }
            }

            if (this.nodes.isEmpty()) {
               return SpellGraph.Validation.invalid("empty_graph", "graph has no nodes");
            } else {
               SpellGraph.Node first = this.nodes.get(0);
               if (!first.kind().acceptsInput(first.inputPort())) {
                  return SpellGraph.Validation.invalid("invalid_input_port", "node 0 kind " + first.kind() + " cannot accept " + first.inputPort());
               } else {
                  boolean sourceFeedsFirst = this.sources.stream().anyMatch(sourcex -> sourcex.feeds(first.inputPort()));
                  if (!sourceFeedsFirst) {
                     return SpellGraph.Validation.invalid("missing_source_edge", "no declared source emits the first node port " + first.inputPort());
                  } else if (!this.nodes.get(this.nodes.size() - 1).kind().isSink()) {
                     return SpellGraph.Validation.invalid("missing_sink", "graph must end in an explicit sink");
                  } else {
                     boolean hasEffect = false;
                     int i = 0;

                     while (i < this.nodes.size()) {
                        SpellGraph.Node node = this.nodes.get(i);
                        if (Double.isFinite(node.costAeu()) && !(node.costAeu() < 0.0)) {
                           if (Double.isFinite(node.costMana()) && !(node.costMana() < 0.0)) {
                              if (node.kind().isEffect()) {
                                 hasEffect = true;
                              }

                              if (i > 0) {
                                 String previous = this.nodes.get(i - 1).kind().outputPort();
                                 if (!node.kind().acceptsInput(node.inputPort())) {
                                    return SpellGraph.Validation.invalid(
                                       "invalid_input_port", "node " + i + " kind " + node.kind() + " cannot accept " + node.inputPort()
                                    );
                                 }

                                 if (!node.inputPort().equals(previous)) {
                                    return SpellGraph.Validation.invalid(
                                       "port_mismatch", "node " + i + " expects " + node.inputPort() + " but previous emits " + previous
                                    );
                                 }
                              }

                              i++;
                              continue;
                           }

                           return SpellGraph.Validation.invalid("bad_cost_mana", "node " + i + " has an invalid MP cost");
                        }

                        return SpellGraph.Validation.invalid("bad_cost_aeu", "node " + i + " has an invalid AEU cost");
                     }

                     if (!hasEffect) {
                        return SpellGraph.Validation.invalid("missing_effect", "graph has no effect node");
                     } else {
                        return this.energyCostAeu() + this.manaCost() <= 0.0
                           ? SpellGraph.Validation.invalid("free_spell", "graph must demand AEU or MP")
                           : SpellGraph.Validation.VALID;
                     }
                  }
               }
            }
         }
      } else {
         return SpellGraph.Validation.invalid("bad_graph_id", "graph id must be namespaced lowercase");
      }
   }

   public double energyCostAeu() {
      return this.nodes.stream().mapToDouble(SpellGraph.Node::costAeu).sum();
   }

   public double manaCost() {
      return this.nodes.stream().mapToDouble(SpellGraph.Node::costMana).sum();
   }

   public boolean requires(SpellSource source) {
      return this.sources.contains(source);
   }

   public record Node(SpellNode kind, String inputPort, double costAeu, double costMana) {
      public Node(SpellNode kind, String inputPort, double costAeu, double costMana) {
         if (kind == null || inputPort == null || inputPort.isBlank()) {
            throw new IllegalArgumentException("spell node requires kind and input port");
         } else if (!Double.isFinite(costAeu) || costAeu < 0.0) {
            throw new IllegalArgumentException("spell node AEU cost must be finite and non-negative");
         } else if (Double.isFinite(costMana) && !(costMana < 0.0)) {
            this.kind = kind;
            this.inputPort = inputPort;
            this.costAeu = costAeu;
            this.costMana = costMana;
         } else {
            throw new IllegalArgumentException("spell node MP cost must be finite and non-negative");
         }
      }
   }

   public record Validation(boolean valid, String errorCode, String message) {
      public static final SpellGraph.Validation VALID = new SpellGraph.Validation(true, "", "");

      public static SpellGraph.Validation invalid(String errorCode, String message) {
         return new SpellGraph.Validation(false, errorCode, message);
      }
   }
}
