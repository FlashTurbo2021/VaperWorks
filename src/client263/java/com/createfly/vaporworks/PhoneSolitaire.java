package com.createfly.vaporworks;
import java.util.*;
/** Klondike, draw one, unlimited stock recycling. Card: suit*13 + rank-1. */
public final class PhoneSolitaire {
    public final List<List<Integer>> columns=new ArrayList<>();
    public final List<Integer> stock=new ArrayList<>(),waste=new ArrayList<>();
    public final int[] hidden=new int[7],foundation=new int[4];
    public int moves;private final Deque<State> undo=new ArrayDeque<>();
    private record State(List<List<Integer>> columns,List<Integer> stock,List<Integer> waste,int[] hidden,int[] foundation,int moves){}
    public PhoneSolitaire(){this(new Random());}
    public PhoneSolitaire(Random random){List<Integer>d=new ArrayList<>();for(int i=0;i<52;i++)d.add(i);Collections.shuffle(d,random);for(int c=0;c<7;c++){columns.add(new ArrayList<>());hidden[c]=c;for(int n=0;n<=c;n++)columns.get(c).add(d.removeLast());}stock.addAll(d);}
    public static int rank(int card){return card%13+1;}
    public static boolean red(int card){return card/13==1||card/13==2;}
    private void save(){undo.push(new State(columns.stream().map(ArrayList::new).map(v->(List<Integer>)v).toList(),new ArrayList<>(stock),new ArrayList<>(waste),hidden.clone(),foundation.clone(),moves));if(undo.size()>100)undo.removeLast();moves++;}
    public void undo(){if(undo.isEmpty())return;var s=undo.pop();columns.clear();for(var c:s.columns)columns.add(new ArrayList<>(c));stock.clear();stock.addAll(s.stock);waste.clear();waste.addAll(s.waste);System.arraycopy(s.hidden,0,hidden,0,7);System.arraycopy(s.foundation,0,foundation,0,4);moves=s.moves;}
    public void draw(){if(stock.isEmpty()&&waste.isEmpty())return;save();if(stock.isEmpty()){while(!waste.isEmpty())stock.add(waste.removeLast());}else waste.add(stock.removeLast());}
    /** source -1 means waste; otherwise tableau column. */
    public boolean move(int source,int index,int destination,boolean toFoundation){
        if(source< -1||source>=7)return false;List<Integer> from=source==-1?waste:columns.get(source);
        if(index<0||index>=from.size()||(source==-1&&index!=from.size()-1)||(source>=0&&index<hidden[source]))return false;
        int card=from.get(index),count=from.size()-index;
        if(toFoundation){if(destination<0||destination>3||count!=1||card/13!=destination||rank(card)!=foundation[destination]+1)return false;}
        else{if(destination<0||destination>=7||destination==source)return false;var to=columns.get(destination);if(to.isEmpty()?rank(card)!=13:red(to.getLast())==red(card)||rank(to.getLast())!=rank(card)+1)return false;
            for(int i=index+1;i<from.size();i++)if(red(from.get(i))==red(from.get(i-1))||rank(from.get(i-1))!=rank(from.get(i))+1)return false;}
        save();var cards=new ArrayList<>(from.subList(index,from.size()));from.subList(index,from.size()).clear();
        if(toFoundation)foundation[destination]++;else columns.get(destination).addAll(cards);
        if(source>=0&&!from.isEmpty()&&hidden[source]>=from.size())hidden[source]=from.size()-1;
        return true;
    }
    public boolean won(){return Arrays.stream(foundation).sum()==52;}
}
